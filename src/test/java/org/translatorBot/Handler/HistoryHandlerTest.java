package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.History.FakeHistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Language;
import org.translatorBot.Model.AppKeyboard;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Ui;
import org.translatorBot.User.FakeUserRepository;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;

import java.time.Instant;
import java.util.List;

/**
 * Модульные тесты для {@link HistoryHandler}.
 * <p>
 * Проверяют показ пустой и непустой истории, очистку и поведение при
 * недоступности хранилища.
 */
class HistoryHandlerTest {

    /** Идентификатор чата. */
    private final long chatId = 100L;
    /** Идентификатор аккаунта пользователя. */
    private final long accountId = 200L;

    /** Заглушка хранилища истории. */
    private FakeHistoryService history;
    /** Заглушка профилей пользователей. */
    private FakeUserRepository users;
    /** Источник текстов интерфейса. */
    private Ui ui;
    /** Проверяемый обработчик. */
    private HistoryHandler handler;

    @BeforeEach
    void setUp() {
        history = new FakeHistoryService();
        history.newestId = 42;
        users = new FakeUserRepository();
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT, java.time.ZoneOffset.UTC);
        ui = new Ui();
        handler = new HistoryHandler(history, users, ui, Platform.TELEGRAM);
    }

    /** Пустая история сопровождается подсказкой и клавиатурой. */
    @Test
    void emptyHistoryShowsHint() {
        Reply reply = handler.show(chatId, accountId);

        Assertions.assertEquals(ui.historyEmpty, reply.text());
        Assertions.assertNotNull(reply.keyboard());
        Assertions.assertEquals(accountId, history.lastAccountId);
        Assertions.assertEquals(HistoryHandler.HISTORY_LIMIT + 1, history.lastLimit);
        Assertions.assertEquals(0, history.lastOffset);
        Assertions.assertEquals(42, history.lastMaxId);
    }

    /** Непустая история содержит записи от новых к старым. */
    @Test
    void nonEmptyHistoryShowsRecords() {
        history.records.add(record(Language.RU, Language.EN, "Привет", "Hello"));
        history.records.add(record(Language.DE, Language.FR, "Hallo", "Bonjour"));

        Reply reply = handler.show(chatId, accountId);

        Assertions.assertTrue(reply.text().startsWith(ui.historyHeader));
        Assertions.assertTrue(reply.text().contains("Привет"));
        Assertions.assertTrue(reply.text().contains("Hello"));
        Assertions.assertTrue(reply.text().contains("Hallo"));
        Assertions.assertTrue(reply.text().contains("Bonjour"));
        Assertions.assertTrue(reply.text().contains("01.01.2026 00:00"));
        Assertions.assertNotNull(reply.keyboard());
    }

    /** Первая страница показывает кнопку перехода к более старым записям. */
    @Test
    void firstPageShowsOlderButtonWhenHistoryIsLonger() {
        addRecords(12);

        Reply reply = handler.show(chatId, accountId);

        List<String> callbacks = callbacks(reply.keyboard());
        Assertions.assertTrue(callbacks.contains("HISTORY_PAGE_0_42"));
        Assertions.assertTrue(callbacks.contains("HISTORY_PAGE_1_42"));
        Assertions.assertTrue(reply.text().contains("10. "));
        Assertions.assertFalse(reply.text().contains("11. "));
    }

    /** Вторая страница продолжает нумерацию и позволяет вернуться к более новым записям. */
    @Test
    void nextPageShowsOlderAndNewerButtons() {
        addRecords(12);

        Reply reply = handler.showPage(chatId, accountId, 1, 42);

        List<String> callbacks = callbacks(reply.keyboard());
        Assertions.assertTrue(callbacks.contains("HISTORY_PAGE_0_42"));
        Assertions.assertFalse(callbacks.contains("HISTORY_PAGE_2_42"));
        Assertions.assertTrue(reply.text().contains("11. "));
        Assertions.assertTrue(reply.text().contains("12. "));
        Assertions.assertEquals(10, history.lastOffset);
        Assertions.assertEquals(42, history.lastMaxId);
        Assertions.assertEquals(HistoryHandler.HISTORY_LIMIT + 1, history.lastLimit);
    }

    /** Если записей хватает ровно на страницу, кнопки «Старее» нет. */
    @Test
    void lastFullPageHasNoOlderButton() {
        addRecords(10);

        Reply reply = handler.show(chatId, accountId);

        Assertions.assertFalse(callbacks(reply.keyboard()).contains("HISTORY_PAGE_1_42"));
    }

    /** При недоступности хранилища показывается предупреждение. */
    @Test
    void unavailableHistoryShowsWarning() {
        history.fail = true;

        Reply reply = handler.show(chatId, accountId);

        Assertions.assertEquals(ui.historyUnavailable, reply.text());
        Assertions.assertNull(reply.keyboard());
    }

    /** Успешная очистка удаляет записи и подтверждается пользователю. */
    @Test
    void clearRemovesHistoryAndConfirms() {
        history.records.add(record(Language.RU, Language.EN, "Привет", "Hello"));

        Reply reply = handler.clear(chatId, accountId);

        Assertions.assertEquals(ui.historyCleared, reply.text());
        Assertions.assertTrue(history.records.isEmpty());
        Assertions.assertEquals(accountId, history.lastAccountId);
        Assertions.assertNotNull(reply.keyboard());
    }

    /** При недоступности хранилища очистка не выполняется. */
    @Test
    void unavailableClearShowsWarning() {
        history.fail = true;

        Reply reply = handler.clear(chatId, accountId);

        Assertions.assertEquals(ui.historyUnavailable, reply.text());
        Assertions.assertNull(reply.keyboard());
    }

    /**
     * Добавляет в историю заданное количество записей.
     *
     * @param count количество записей
     */
    private void addRecords(int count) {
        for (int i = 1; i <= count; i++) {
            history.records.add(record(Language.RU, Language.EN,
                    "source-" + i, "translated-" + i));
        }
    }

    /**
     * Извлекает callback-данные всех кнопок клавиатуры.
     *
     * @param keyboard клавиатура
     * @return плоский список callback-данных
     */
    private List<String> callbacks(AppKeyboard keyboard) {
        return keyboard.rows().stream()
                .flatMap(List::stream)
                .map(button -> button.callbackData())
                .toList();
    }

    /**
     * Формирует тестовую запись истории.
     *
     * @param source     язык-источник
     * @param target     язык-цель
     * @param sourceText исходный текст
     * @param translated переведённый текст
     * @return запись истории
     */
    private TranslationRecord record(Language source, Language target,
                                     String sourceText, String translated) {
        return new TranslationRecord(
                MessageType.TEXT, source, target, sourceText, translated,
                null, Instant.parse("2026-01-01T00:00:00Z"));
    }
}
