package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.History.Platform;
import org.translatorBot.Language;
import org.translatorBot.Model.AppKeyboard;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserCallback;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.MessageSender;
import org.translatorBot.Session.InMemorySessionStore;
import org.translatorBot.Session.Session;
import org.translatorBot.Session.SessionStore;
import org.translatorBot.User.FakeUserRepository;

import java.nio.file.Path;

/**
 * Модульные тесты для {@link Router}.
 * <p>
 * Проверяют маршрутизацию: что {@link Router} вызывает нужный метод
 * у нужного обработчика в зависимости от типа входящей модели и состояния
 * сессии, а также регистрирует пользователя и отправляет готовый ответ.
 */
class RouterTest {
    private final long chatId = 100L;

    private SessionStore sessions;
    private FakeSender sender;
    private FakeCommandHandler fakeCommands;
    private FakeCallbackHandler fakeCallbacks;
    private FakeDialogFlow fakeFlow;
    private FakeTextHandler fakeText;
    private FakeDocumentHandler fakeDocuments;
    private FakeVoiceHandler fakeVoice;
    private FakePhotoHandler fakePhotos;
    private FakeUserRepository users;

    private Router router;

    /** Настраивает заглушки обработчиков и создаёт {@link Router} перед каждым тестом. */
    @BeforeEach
    void setUp() {
        sessions = new InMemorySessionStore();
        sender = new FakeSender();
        fakeCommands = new FakeCommandHandler();
        fakeCallbacks = new FakeCallbackHandler();
        fakeFlow = new FakeDialogFlow();
        fakeText = new FakeTextHandler();
        fakeDocuments = new FakeDocumentHandler();
        fakeVoice = new FakeVoiceHandler();
        fakePhotos = new FakePhotoHandler();
        users = new FakeUserRepository();

        router = new Router(sender, sessions, fakeCommands, fakeCallbacks, fakeFlow,
                fakeText, fakeDocuments, fakeVoice, fakePhotos, Platform.TELEGRAM, users);
    }

    /** Сообщение с командой уходит в {@link CommandHandler}. */
    @Test
    void commandGoesToCommandHandler() {
        router.handleMessage(new UserMessage(chatId, "/start"));

        Assertions.assertEquals(1, fakeCommands.handleCalls);
        Assertions.assertEquals(0, fakeCallbacks.handleCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
    }

    /** В команду передаётся идентификатор аккаунта пользователя. */
    @Test
    void commandReceivesAccountId() {
        router.handleMessage(new UserMessage(chatId, 777L, "/history"));

        Assertions.assertEquals(777L, fakeCommands.lastAccountId);
    }

    /** Каждое входящее сообщение регистрирует пользователя. */
    @Test
    void messageRegistersUser() {
        router.handleMessage(new UserMessage(chatId, 777L, "/start").withUserName("Илья"));

        Assertions.assertEquals(1, users.createOrUpdateCalls);
    }

    /** Callback-запрос подтверждается и уходит в {@link CallbackHandler}. */
    @Test
    void callbackGoesToCallbackHandler() {
        router.handleCallback(new UserCallback(chatId, "cb-1", "TRANSLATE"));

        Assertions.assertEquals(1, fakeCallbacks.handleCalls);
        Assertions.assertEquals(0, fakeCommands.handleCalls);
        Assertions.assertEquals(1, sender.ackCalls);
        Assertions.assertEquals("cb-1", sender.lastAckId);
    }

    /** Готовый ответ обработчика отправляется через платформу. */
    @Test
    void replyIsSentThroughSender() {
        fakeCommands.reply = new Reply(chatId, "Ответ", null);

        router.handleMessage(new UserMessage(chatId, "/start"));

        Assertions.assertEquals(1, sender.sendCalls);
        Assertions.assertEquals("Ответ", sender.lastText);
    }

    /** Ответ с документом отправляется как документ. */
    @Test
    void documentReplyIsSentAsDocument() {
        fakeCommands.reply = new Reply(chatId, "Готово")
                .withDocument("test.txt", new byte[]{1, 2});

        router.handleMessage(new UserMessage(chatId, "/start"));

        Assertions.assertEquals(1, sender.sendDocumentCalls);
        Assertions.assertEquals("test.txt", sender.lastDocumentName);
    }

    /** Голосовые части ответа отправляются отдельными сообщениями. */
    @Test
    void voicePartsAreSentSeparately() {
        fakeCommands.reply = new Reply(chatId, "Готово")
                .withVoices(java.util.List.of(new byte[]{1}, new byte[]{2}));

        router.handleMessage(new UserMessage(chatId, "/start"));

        Assertions.assertEquals(2, sender.sendVoiceCalls);
    }

    /** Текст в состоянии WAITING_TEXT уходит в {@link TextHandler}. */
    @Test
    void textGoesToTextHandlerWhenWaiting() {
        Session session = sessions.get(chatId);
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);

        router.handleMessage(new UserMessage(chatId, "Привет"));

        Assertions.assertEquals(1, fakeText.handleCalls);
        Assertions.assertEquals(0, fakeCommands.handleCalls);
        Assertions.assertEquals(0, fakeFlow.showUseStartCalls);
    }

    /** Файл в состоянии WAITING_TEXT уходит в {@link DocumentHandler}. */
    @Test
    void documentGoesToDocumentHandlerWhenWaiting() {
        Session session = sessions.get(chatId);
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);

        router.handleMessage(new UserMessage(chatId, "doc-1", "test.txt", 100L));

        Assertions.assertEquals(1, fakeDocuments.handleCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
    }

    /** Голосовое в состоянии WAITING_TEXT уходит в {@link VoiceHandler}. */
    @Test
    void voiceGoesToVoiceHandlerWhenWaiting() {
        Session session = sessions.get(chatId);
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);

        router.handleMessage(new UserMessage(chatId, "voice-1", 5));

        Assertions.assertEquals(1, fakeVoice.handleCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
    }

    /** Фото в состоянии WAITING_TEXT уходит в {@link PhotoHandler}. */
    @Test
    void photoGoesToPhotoHandlerWhenWaiting() {
        Session session = sessions.get(chatId);
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);

        router.handleMessage(new UserMessage(chatId, chatId, MessageType.PHOTO, null,
                "photo-1", "photo.jpg", 100L, null, null));

        Assertions.assertEquals(1, fakePhotos.handleCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
        Assertions.assertEquals(0, fakeVoice.handleCalls);
    }

    /** Материал без выбранных языков перенаправляется на выбор языка. */
    @Test
    void materialWithoutLanguagesGoesToStartSourceChoice() {
        sessions.get(chatId).setState(Session.State.WAITING_TEXT);

        router.handleMessage(new UserMessage(chatId, "Привет"));

        Assertions.assertEquals(1, fakeFlow.startSourceChoiceCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
    }

    /** Текст вне сценария (IDLE) показывает подсказку через {@link DialogFlow}. */
    @Test
    void textOutsideScenarioGoesToShowUseStart() {
        router.handleMessage(new UserMessage(chatId, "Просто текст"));

        Assertions.assertEquals(1, fakeFlow.showUseStartCalls);
        Assertions.assertEquals(0, fakeCommands.handleCalls);
        Assertions.assertEquals(0, fakeText.handleCalls);
    }

    // ---------- Заглушки обработчиков ----------

    /** Заглушка {@link MessageSender}, запоминающая отправленные ответы. */
    private static class FakeSender implements MessageSender {
        int sendCalls;
        String lastText;
        int sendDocumentCalls;
        String lastDocumentName;
        int sendVoiceCalls;
        int ackCalls;
        String lastAckId;

        @Override
        public void send(long chatId, String text) {
            send(chatId, text, null);
        }

        @Override
        public void send(long chatId, String text, AppKeyboard keyboard) {
            sendCalls++;
            lastText = text;
        }

        @Override
        public void ackCallback(String callbackId) {
            ackCalls++;
            lastAckId = callbackId;
        }

        @Override
        public Path download(String fileId) {
            return null;
        }

        @Override
        public void sendDocument(long chatId, String fileName, byte[] content,
                                 String caption, AppKeyboard keyboard) {
            sendDocumentCalls++;
            lastDocumentName = fileName;
        }

        @Override
        public void sendVoice(long chatId, byte[] audio, String fileName) {
            sendVoiceCalls++;
        }
    }

    /** Заглушка {@link CommandHandler}, считающая вызовы. */
    private static class FakeCommandHandler extends CommandHandler {
        int handleCalls;
        long lastAccountId;
        Reply reply;

        FakeCommandHandler() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public Reply handle(long chatId, long accountId, String text, Session session) {
            handleCalls++;
            lastAccountId = accountId;
            return reply;
        }
    }

    /** Заглушка {@link CallbackHandler}, считающая вызовы. */
    private static class FakeCallbackHandler extends CallbackHandler {
        int handleCalls;

        FakeCallbackHandler() {
            super(null, null, null, null, null, null, null, null, null);
        }

        @Override
        public Reply handle(UserCallback q) {
            handleCalls++;
            return null;
        }
    }

    /** Заглушка {@link DialogFlow}, считающая вызовы методов. */
    private static class FakeDialogFlow extends DialogFlow {
        int startSourceChoiceCalls;
        int showUseStartCalls;

        FakeDialogFlow() {
            super(null);
        }

        @Override
        public Reply startSourceChoice(long chatId, Session s) {
            startSourceChoiceCalls++;
            return null;
        }

        @Override
        public Reply showUseStart(long chatId) {
            showUseStartCalls++;
            return null;
        }
    }

    /** Заглушка {@link TextHandler}. */
    private static class FakeTextHandler extends TextHandler {
        int handleCalls;

        FakeTextHandler() {
            super(null, null, null, null, null);
        }

        @Override
        public Reply handle(UserMessage message, Session session) {
            handleCalls++;
            return null;
        }
    }

    /** Заглушка {@link DocumentHandler}. */
    private static class FakeDocumentHandler extends DocumentHandler {
        int handleCalls;

        FakeDocumentHandler() {
            super(null, null, null, null, null, null);
        }

        @Override
        public Reply handle(UserMessage message, Session session) {
            handleCalls++;
            return null;
        }
    }

    /** Заглушка {@link VoiceHandler}. */
    private static class FakeVoiceHandler extends VoiceHandler {
        int handleCalls;

        FakeVoiceHandler() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public Reply handle(UserMessage message, Session session) {
            handleCalls++;
            return null;
        }
    }

    /** Заглушка {@link PhotoHandler}. */
    private static class FakePhotoHandler extends PhotoHandler {
        int handleCalls;

        FakePhotoHandler() {
            super(null, null, null, null, null, null, null);
        }

        @Override
        public Reply handle(UserMessage message, Session session) {
            handleCalls++;
            return null;
        }
    }
}
