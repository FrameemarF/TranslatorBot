package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.History.FakeHistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.Language;
import org.translatorBot.Model.UserCallback;
import org.translatorBot.Session.InMemorySessionStore;
import org.translatorBot.Session.Session;
import org.translatorBot.Session.SessionStore;
import org.translatorBot.Ui;
import org.translatorBot.User.FakeUserRepository;
import org.translatorBot.User.ResponseMode;

/**
 * Модульные тесты для {@link CallbackHandler}.
 */
class CallbackHandlerTest {

    private final long chatId = 100L;

    private Ui ui;
    private SessionStore sessions;
    private Session session;
    private FakeDialogFlow flow;
    private FakeHistoryService history;
    private FakeProfileHandler profile;
    private FakeSettingsHandler settings;
    private FakeStatsHandler stats;
    private FakeUserRepository users;
    private CallbackHandler handler;

    @BeforeEach
    void setUp() {
        ui = new Ui();
        sessions = new InMemorySessionStore();
        session = sessions.get(chatId);
        flow = new FakeDialogFlow();
        history = new FakeHistoryService();
        profile = new FakeProfileHandler();
        settings = new FakeSettingsHandler();
        stats = new FakeStatsHandler();
        users = new FakeUserRepository();
        HistoryHandler historyHandler = new HistoryHandler(
                history, users, ui, Platform.TELEGRAM);
        handler = new CallbackHandler(sessions, flow, historyHandler,
                profile, settings, stats, users, Platform.TELEGRAM, ui);
    }

    private UserCallback createCallback(String data) {
        return new UserCallback(chatId, "cb-123", data);
    }

    @Test
    void translateCallsStartTranslation() {
        handler.handle(createCallback("TRANSLATE"));
        Assertions.assertEquals(1, flow.startTranslationCalls);
        Assertions.assertSame(session, flow.lastSession);
    }

    @Test
    void changeLangCallsStartSourceChoice() {
        handler.handle(createCallback("CHANGE_LANG"));
        Assertions.assertEquals(1, flow.startSourceChoiceCalls);
    }

    @Test
    void helpCallsShowHelp() {
        handler.handle(createCallback("HELP"));
        Assertions.assertEquals(1, flow.showHelpCalls);
    }

    @Test
    void moreCallsAskForText() {
        handler.handle(createCallback("MORE"));
        Assertions.assertEquals(1, flow.askForTextCalls);
    }

    @Test
    void menuCallsShowMenu() {
        handler.handle(createCallback("MENU"));
        Assertions.assertEquals(1, flow.showMenuCalls);
    }

    @Test
    void sourceLanguageButtonCallsPickSource() {
        handler.handle(createCallback("SRC_DE"));
        Assertions.assertEquals(1, flow.pickSourceCalls);
        Assertions.assertEquals(Language.DE, flow.lastLanguage);
    }

    @Test
    void targetLanguageButtonCallsPickTarget() {
        handler.handle(createCallback("TGT_FR"));
        Assertions.assertEquals(1, flow.pickTargetCalls);
        Assertions.assertEquals(Language.FR, flow.lastLanguage);
    }

    @Test
    void unknownLanguageCodeCallsShowUnknown() {
        handler.handle(createCallback("SRC_XX"));
        Assertions.assertEquals(1, flow.showUnknownCalls);
        Assertions.assertEquals(0, flow.pickSourceCalls);
    }

    @Test
    void unknownPrefixCallsShowUnknown() {
        handler.handle(createCallback("UNKNOWN_DE"));
        Assertions.assertEquals(1, flow.showUnknownCalls);
    }

    /** Кнопка «История» запрашивает последние переводы пользователя. */
    @Test
    void historyButtonShowsHistory() {
        handler.handle(createCallback("HISTORY"));

        Assertions.assertEquals(1, history.recentCalls);
        Assertions.assertEquals(chatId, history.lastAccountId);
        Assertions.assertEquals(HistoryHandler.HISTORY_LIMIT + 1, history.lastLimit);
        Assertions.assertEquals(0, history.lastOffset);
    }

    /** Кнопка страницы запрашивает историю с нужным смещением и границей снимка. */
    @Test
    void historyPageButtonRequestsOffset() {
        handler.handle(createCallback("HISTORY_PAGE_2_42"));

        Assertions.assertEquals(1, history.recentCalls);
        Assertions.assertEquals(2 * HistoryHandler.HISTORY_LIMIT, history.lastOffset);
        Assertions.assertEquals(42, history.lastMaxId);
    }

    /** Старый формат кнопки без границы снимка тоже поддерживается. */
    @Test
    void legacyHistoryPageButtonUsesUnboundedSnapshot() {
        handler.handle(createCallback("HISTORY_PAGE_2"));

        Assertions.assertEquals(1, history.recentCalls);
        Assertions.assertEquals(Long.MAX_VALUE, history.lastMaxId);
    }

    /** Некорректная страница в callback-данных не ломает обработку. */
    @Test
    void invalidHistoryPageShowsUnknown() {
        handler.handle(createCallback("HISTORY_PAGE_bad"));

        Assertions.assertEquals(1, flow.showUnknownCalls);
        Assertions.assertEquals(0, history.recentCalls);
    }

    /** Кнопка «Очистить историю» удаляет историю пользователя. */
    @Test
    void clearHistoryButtonClearsHistory() {
        handler.handle(createCallback("CLEAR_HISTORY"));

        Assertions.assertEquals(1, history.clearCalls);
        Assertions.assertEquals(chatId, history.lastAccountId);
    }

    /** Кнопка «Профиль» показывает профиль. */
    @Test
    void profileButtonShowsProfile() {
        handler.handle(createCallback("PROFILE"));
        Assertions.assertEquals(1, profile.showCalls);
    }

    /** Кнопка «Статистика» показывает статистику. */
    @Test
    void statsButtonShowsStats() {
        handler.handle(createCallback("STATS"));
        Assertions.assertEquals(1, stats.showCalls);
    }

    /** Кнопка выбора языка-цели сохраняет настройку. */
    @Test
    void targetSettingSavesLanguage() {
        handler.handle(createCallback(ui.setTargetPrefix + "DE"));

        Assertions.assertEquals(1, settings.targetCalls);
        Assertions.assertEquals(Language.DE, settings.lastTarget);
    }

    /** Кнопка «Не задан» сбрасывает язык-цель. */
    @Test
    void noneTargetResetsLanguage() {
        handler.handle(createCallback(ui.setTargetNone));

        Assertions.assertEquals(1, settings.targetCalls);
        Assertions.assertNull(settings.lastTarget);
    }

    /** Кнопка режима ответа сохраняет режим. */
    @Test
    void modeSettingSavesMode() {
        handler.handle(createCallback(ui.setModeVoice));

        Assertions.assertEquals(1, settings.modeCalls);
        Assertions.assertEquals(ResponseMode.TEXT_AND_VOICE, settings.lastMode);
    }

    private static class FakeDialogFlow extends DialogFlow {
        int startSourceChoiceCalls;
        int startTranslationCalls;
        int showHelpCalls;
        int askForTextCalls;
        int showMenuCalls;
        int pickSourceCalls;
        int pickTargetCalls;
        int showUnknownCalls;

        Language lastLanguage;
        Session lastSession;

        FakeDialogFlow() {
            super(null);
        }

        @Override public Reply startSourceChoice(long chatId, Session s) { startSourceChoiceCalls++; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply startTranslation(long chatId, Session s, Language target) { startTranslationCalls++; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply showHelp(long chatId) { showHelpCalls++; return new Reply(chatId, ""); }
        @Override public Reply askForText(long chatId, Session s) { askForTextCalls++; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply showMenu(long chatId, Session s) { showMenuCalls++; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply pickSource(long chatId, Session s, Language source) { pickSourceCalls++; lastLanguage = source; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply pickTarget(long chatId, Session s, Language target) { pickTargetCalls++; lastLanguage = target; lastSession = s; return new Reply(chatId, ""); }
        @Override public Reply showUnknown(long chatId) { showUnknownCalls++; return new Reply(chatId, ""); }
    }

    private static class FakeProfileHandler extends ProfileHandler {
        int showCalls;

        FakeProfileHandler() {
            super(null, null, null, null);
        }

        @Override public Reply show(long chatId, long accountId) { showCalls++; return new Reply(chatId, ""); }
    }

    private static class FakeSettingsHandler extends SettingsHandler {
        int targetCalls;
        int modeCalls;
        Language lastTarget;
        ResponseMode lastMode;

        FakeSettingsHandler() {
            super(null, null, null);
        }

        @Override public Reply selectTarget(long chatId, long accountId, Language target) {
            targetCalls++;
            lastTarget = target;
            return new Reply(chatId, "");
        }

        @Override public Reply selectMode(long chatId, long accountId, ResponseMode mode) {
            modeCalls++;
            lastMode = mode;
            return new Reply(chatId, "");
        }
    }

    private static class FakeStatsHandler extends StatsHandler {
        int showCalls;

        FakeStatsHandler() {
            super(null, null);
        }

        @Override public Reply show(long chatId) { showCalls++; return new Reply(chatId, ""); }
    }
}
