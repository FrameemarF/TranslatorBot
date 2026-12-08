package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.History.FakeHistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Language;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Service.Speech.SpeechSynthesisService;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;
import org.translatorBot.User.FakeUserRepository;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Модульные тесты для {@link TextHandler}.
 */
class TextHandlerTest {

    private final long chatId = 100L;

    private FakeTranslator translator;
    private FakeHistoryService history;
    private Ui ui;
    private TextHandler handler;
    private Session session;

    @BeforeEach
    void setUp() {
        translator = new FakeTranslator();
        history = new FakeHistoryService();
        ui = new Ui();
        FakeUserRepository users = new FakeUserRepository();
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT, ZoneOffset.UTC);
        SpeechSynthesisService tts = (text, language) -> List.of();
        VoiceReplyPreparer voiceReply = new VoiceReplyPreparer(
                tts, users, Platform.TELEGRAM);
        handler = new TextHandler(translator, ui, history, Platform.TELEGRAM, voiceReply);
        session = new Session();
        session.setSource(Language.RU);
        session.setTarget(Language.EN);
        session.setState(Session.State.WAITING_TEXT);
    }

    /** Создает UserMessage с текстом. */
    private UserMessage createMessage(String text) {
        return new UserMessage(chatId, text);
    }

    @Test
    void shouldRejectBlankText() {
        Reply reply = handler.handle(createMessage("   "), session);
        Assertions.assertEquals(ui.emptyText, reply.text());
        Assertions.assertEquals(0, translator.translateCalls);
    }

    @Test
    void shouldRejectTooLongText() {
        String longText = "a".repeat(TranslationService.MAX_TEXT_LENGTH + 1);
        Reply reply = handler.handle(createMessage(longText), session);
        Assertions.assertEquals(ui.tooLong, reply.text());
        Assertions.assertEquals(0, translator.translateCalls);
    }

    @Test
    void shouldTranslateTextAndChangeState() {
        translator.result = "Hello";
        translator.detectedLanguage = Language.RU;
        Reply reply = handler.handle(createMessage("Привет"), session);

        Assertions.assertEquals(1, translator.translateCalls);
        Assertions.assertEquals("Привет", translator.lastText);
        Assertions.assertEquals(ui.translation("Hello"), reply.text());
        Assertions.assertNotNull(reply.keyboard());
        Assertions.assertEquals(Session.State.IDLE, session.getState());
        Assertions.assertEquals(1, history.saveCalls);
        Assertions.assertEquals(chatId, history.lastAccountId);
        TranslationRecord saved = history.lastSaved;
        Assertions.assertEquals(MessageType.TEXT, saved.materialType());
        Assertions.assertEquals(Language.RU, saved.source());
        Assertions.assertEquals(Language.EN, saved.target());
        Assertions.assertEquals("Привет", saved.sourceText());
        Assertions.assertEquals("Hello", saved.translatedText());
    }

    /** Если история недоступна, перевод отправляется с предупреждением. */
    @Test
    void shouldWarnWhenHistoryIsUnavailable() {
        translator.detectedLanguage = Language.RU;
        translator.result = "Hello";
        history.fail = true;

        Reply reply = handler.handle(createMessage("Привет"), session);

        Assertions.assertTrue(reply.text().contains(ui.historySaveFailed));
        Assertions.assertEquals(Session.State.IDLE, session.getState());
    }

    /** При ошибке перевода история не сохраняется. */
    @Test
    void shouldNotSaveHistoryWhenTranslationFails() {
        translator.shouldThrow = true;
        translator.detectedLanguage = Language.RU;

        handler.handle(createMessage("Привет"), session);

        Assertions.assertEquals(0, history.saveCalls);
    }

    @Test
    void shouldHandleTranslationError() {
        translator.shouldThrow = true;
        translator.detectedLanguage = Language.RU;
        Reply reply = handler.handle(createMessage("Привет"), session);
        Assertions.assertEquals(ui.translateErr, reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void shouldRejectWrongLanguage() {
        translator.detectedLanguage = Language.EN;
        Reply reply = handler.handle(createMessage("Hello"), session);

        Assertions.assertTrue(reply.text().contains("не совпадает"));
        Assertions.assertEquals(0, translator.translateCalls);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void shouldTranslateWhenLanguageDetectionFails() {
        translator.detectedLanguage = null;
        translator.result = "Привет";
        Reply reply = handler.handle(createMessage("Hello"), session);

        Assertions.assertEquals(1, translator.translateCalls);
        Assertions.assertEquals(ui.translation("Привет"), reply.text());
    }

    /** Заглушка TranslationService. */
    private static class FakeTranslator implements TranslationService {
        int translateCalls;
        String lastText;
        String result = "translated";
        boolean shouldThrow = false;
        Language detectedLanguage = Language.RU;

        @Override
        public String translate(String text, Language from, Language to) {
            translateCalls++;
            lastText = text;
            if (shouldThrow) throw new TranslationException("Translation failed");
            return result;
        }

        @Override
        public java.util.Optional<Language> detect(String text) {
            if (shouldThrow) throw new TranslationException("Detection failed");
            return java.util.Optional.ofNullable(detectedLanguage);
        }
    }
}
