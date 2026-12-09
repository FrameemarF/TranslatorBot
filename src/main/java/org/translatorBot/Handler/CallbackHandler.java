package org.translatorBot.Handler;

import org.translatorBot.History.Platform;
import org.translatorBot.Language;
import org.translatorBot.LanguageCatalog;
import org.translatorBot.Model.UserCallback;
import org.translatorBot.Session.Session;
import org.translatorBot.Session.SessionStore;
import org.translatorBot.Ui;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;
import org.translatorBot.User.UserRepository;

import java.util.Optional;

/**
 * Обработчик нажатий inline-кнопок.
 * <p>
 * Не отправляет сообщения и не подтверждает callback: это делает {@link Router}.
 */
public class CallbackHandler {
    private final SessionStore sessions;
    private final DialogFlow flow;
    private final HistoryHandler history;
    private final ProfileHandler profile;
    private final SettingsHandler settings;
    private final StatsHandler stats;
    private final UserRepository users;
    private final Platform platform;
    private final Ui ui;
    private final LanguageCatalog languages = new LanguageCatalog();

    /**
     * @param sessions хранилище сессий
     * @param flow     шаги диалога
     * @param history  история
     * @param profile  профиль
     * @param settings настройки
     * @param stats    статистика
     * @param users    профили пользователей
     * @param platform платформа
     * @param ui       тексты интерфейса
     */
    public CallbackHandler(SessionStore sessions, DialogFlow flow, HistoryHandler history,
                           ProfileHandler profile, SettingsHandler settings, StatsHandler stats,
                           UserRepository users, Platform platform, Ui ui) {
        this.sessions = sessions;
        this.flow = flow;
        this.history = history;
        this.profile = profile;
        this.settings = settings;
        this.stats = stats;
        this.users = users;
        this.platform = platform;
        this.ui = ui;
    }

    /**
     * Выполняет действие кнопки.
     *
     * @param q универсальный callback
     * @return ответ на действие
     */
    public Reply handle(UserCallback q) {
        long chatId = q.chatId();
        long accountId = q.accountId();
        Session session = sessions.get(accountId);
        String data = q.data();

        return switch (data) {
            case "TRANSLATE" -> flow.startTranslation(chatId, session, defaultTarget(accountId));
            case "CHANGE_LANG" -> flow.startSourceChoice(chatId, session);
            case "HELP" -> flow.showHelp(chatId);
            case "MORE" -> flow.askForText(chatId, session);
            case "MENU" -> flow.showMenu(chatId, session);
            case "HISTORY" -> history.show(chatId, accountId);
            case "CLEAR_HISTORY" -> history.clear(chatId, accountId);
            case "PROFILE" -> profile.show(chatId, accountId);
            case "SETTINGS" -> settings.show(chatId, accountId);
            case "STATS" -> stats.show(chatId);
            default -> handleOther(chatId, accountId, session, data);
        };
    }

    /**
     * Обрабатывает настройки, страницы истории и выбор языка.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @param session   сессия пользователя
     * @param data      данные кнопки
     * @return ответ или {@code null}, если данные неизвестны
     */
    private Reply handleOther(long chatId, long accountId, Session session, String data) {
        Reply reply = handleSettings(chatId, accountId, data);
        if (reply != null) {
            return reply;
        }
        reply = handleHistoryPage(chatId, accountId, data);
        if (reply != null) {
            return reply;
        }
        return handleLanguage(chatId, session, data);
    }

    /**
     * Обрабатывает кнопки настроек.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @param data      данные кнопки
     * @return ответ или {@code null}, если данные не относятся к настройкам
     */
    private Reply handleSettings(long chatId, long accountId, String data) {
        if (ui.setModeText.equals(data)) {
            return settings.selectMode(chatId, accountId, ResponseMode.TEXT);
        }
        if (ui.setModeVoice.equals(data)) {
            return settings.selectMode(chatId, accountId, ResponseMode.TEXT_AND_VOICE);
        }
        if (!data.startsWith(ui.setTargetPrefix)) {
            return null;
        }
        String value = data.substring(ui.setTargetPrefix.length());
        if ("NONE".equals(value)) {
            return settings.selectTarget(chatId, accountId, null);
        }
        Optional<Language> language = languages.findByName(value);
        if (language.isEmpty()) {
            return flow.showUnknown(chatId);
        }
        return settings.selectTarget(chatId, accountId, language.get());
    }

    /**
     * Разбирает кнопки навигации вида {@code HISTORY_PAGE_2_12345}.
     * Поддерживается и старый формат без границы снимка.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @param data      данные кнопки
     * @return ответ или {@code null}, если данные не относятся к истории
     */
    private Reply handleHistoryPage(long chatId, long accountId, String data) {
        if (!data.startsWith(ui.historyPagePrefix)) {
            return null;
        }
        try {
            String value = data.substring(ui.historyPagePrefix.length());
            int separator = value.indexOf('_');
            String pagePart = separator >= 0 ? value.substring(0, separator) : value;
            long anchorId = separator >= 0
                    ? Long.parseLong(value.substring(separator + 1))
                    : Long.MAX_VALUE;
            int page = Integer.parseInt(pagePart);
            if (page < 0 || anchorId < 0) {
                return flow.showUnknown(chatId);
            }
            return history.showPage(chatId, accountId, page, anchorId);
        } catch (NumberFormatException e) {
            return flow.showUnknown(chatId);
        }
    }

    /**
     * Разбирает кнопки выбора языка {@code SRC_DE} / {@code TGT_FR}.
     *
     * @param chatId  идентификатор чата
     * @param session сессия пользователя
     * @param data    данные кнопки
     * @return ответ на выбор языка
     */
    private Reply handleLanguage(long chatId, Session session, String data) {
        Optional<Language> language = data.length() > 4
                ? languages.findByName(data.substring(4))
                : Optional.empty();
        if (language.isPresent() && data.startsWith("SRC_")) {
            return flow.pickSource(chatId, session, language.get());
        }
        if (language.isPresent() && data.startsWith("TGT_")) {
            return flow.pickTarget(chatId, session, language.get());
        }
        return flow.showUnknown(chatId);
    }

    /**
     * Возвращает язык-цель по умолчанию.
     *
     * @param accountId идентификатор аккаунта
     * @return язык или {@code null}
     */
    private Language defaultTarget(long accountId) {
        return users.profile(platform, accountId)
                .map(UserProfile::target)
                .orElse(null);
    }
}
