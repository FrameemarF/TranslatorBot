package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.translatorBot.History.FakeHistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Language;
import org.translatorBot.Model.AppKeyboard;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.MessageSender;
import org.translatorBot.Service.Speech.SpeechRecognitionService;
import org.translatorBot.Service.Speech.SpeechSynthesisService;
import org.translatorBot.Service.Speech.SpeechUnavailableException;
import org.translatorBot.Service.Speech.SpeechUnrecognizedException;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;
import org.translatorBot.User.FakeUserRepository;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * Модульные тесты для {@link VoiceHandler}.
 */
class VoiceHandlerTest {
    private final long chatId = 100L;
    private final String fileId = "voice-file-id";

    @TempDir
    Path tempDir;

    private RecordingSender sender;
    private FakeSpeech speech;
    private FakeTranslator translator;
    private FakeHistoryService history;
    private Ui ui;
    private VoiceHandler handler;
    private Session session;

    @BeforeEach
    void setUp() {
        sender = new RecordingSender(tempDir);
        speech = new FakeSpeech();
        translator = new FakeTranslator();
        history = new FakeHistoryService();
        ui = new Ui();
        FakeUserRepository users = new FakeUserRepository();
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT, ZoneOffset.UTC);
        SpeechSynthesisService tts = (text, language) -> List.of();
        VoiceReplyPreparer voiceReply = new VoiceReplyPreparer(
                tts, users, Platform.TELEGRAM);
        handler = new VoiceHandler(sender, speech, translator, ui, history,
                Platform.TELEGRAM, voiceReply);
        session = new Session();
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);
    }

    private UserMessage voiceMessage(int duration) {
        return new UserMessage(chatId, fileId, duration);
    }

    @Test
    void successfulVoiceIsTranslatedAndAnswered() {
        translator.detectedLanguage = Language.RU;
        Reply reply = handler.handle(voiceMessage(10), session);
        Assertions.assertEquals(ui.recognized("Привет, мир") + "\n" + ui.translation("Hello, world"),
                reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
        Assertions.assertEquals(1, history.saveCalls);
        TranslationRecord saved = history.lastSaved;
        Assertions.assertEquals(MessageType.VOICE, saved.materialType());
        Assertions.assertEquals("Привет, мир", saved.sourceText());
        Assertions.assertEquals("Hello, world", saved.translatedText());
    }

    /** Если история недоступна, перевод отправляется с предупреждением. */
    @Test
    void warnsWhenHistoryIsUnavailable() {
        translator.detectedLanguage = Language.RU;
        history.fail = true;

        Reply reply = handler.handle(voiceMessage(10), session);

        Assertions.assertTrue(reply.text().contains(ui.historySaveFailed));
    }

    @Test
    void tooLongVoiceIsRejectedWithoutProcessing() {
        Reply reply = handler.handle(voiceMessage(31), session);
        Assertions.assertEquals(ui.voiceTooLong, reply.text());
        Assertions.assertEquals(0, sender.downloadCount);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void voiceExactlyAtLimitIsAccepted() {
        translator.detectedLanguage = Language.RU;
        handler.handle(voiceMessage(30), session);
        Assertions.assertEquals(1, sender.downloadCount);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void zeroDurationVoiceIsRejected() {
        Reply reply = handler.handle(voiceMessage(0), session);
        Assertions.assertEquals(ui.speechUnrecognized, reply.text());
        Assertions.assertEquals(0, sender.downloadCount);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void unrecognizedSpeechShowsHint() {
        speech.error = new SpeechUnrecognizedException();
        Reply reply = handler.handle(voiceMessage(10), session);
        Assertions.assertEquals(ui.speechUnrecognized, reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void unavailableSpeechServiceShowsUnavailableMessage() {
        speech.error = new SpeechUnavailableException("api key missing");
        Reply reply = handler.handle(voiceMessage(10), session);
        Assertions.assertEquals(ui.speechUnavailable, reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void translationFailureShowsTranslateError() {
        translator.fail = true;
        translator.detectedLanguage = Language.RU;
        Reply reply = handler.handle(voiceMessage(10), session);
        Assertions.assertEquals(ui.translateErr, reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void wrongLanguageIsRejected() {
        translator.detectedLanguage = Language.EN;
        Reply reply = handler.handle(voiceMessage(10), session);

        Assertions.assertTrue(reply.text().contains("не совпадает"));
        Assertions.assertEquals(0, translator.translateCalls);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void nullDetectedLanguageStillTranslates() {
        translator.detectedLanguage = null;
        handler.handle(voiceMessage(10), session);

        Assertions.assertEquals(1, translator.translateCalls);
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    /** Заглушка отправителя: умеет только скачивать файлы. */
    private static class RecordingSender implements MessageSender {
        private final Path tempDir;
        byte[] content = new byte[]{1, 2, 3};
        int downloadCount = 0;

        RecordingSender(Path tempDir) {
            this.tempDir = tempDir;
        }

        @Override
        public void send(long chatId, String text) {}

        @Override
        public void send(long chatId, String text, AppKeyboard keyboard) {}

        @Override
        public Path download(String fileId) {
            downloadCount++;
            try {
                Path file = tempDir.resolve("voice-" + downloadCount + ".ogg");
                Files.write(file, content);
                return file;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        public void ackCallback(String callbackId) {}

        @Override
        public void sendDocument(long chatId, String fileName, byte[] content,
                                 String caption, AppKeyboard keyboard) {}

        @Override
        public void sendVoice(long chatId, byte[] audio, String fileName) {}
    }

    private static class FakeSpeech implements SpeechRecognitionService {
        String reply = "Привет, мир";
        RuntimeException error;

        @Override
        public String recognize(byte[] audio, String fileName, Language language) {
            if (error != null) throw error;
            return reply;
        }
    }

    private static class FakeTranslator implements TranslationService {
        String reply = "Hello, world";
        boolean fail = false;
        int translateCalls = 0;
        Language detectedLanguage = Language.RU;

        @Override
        public String translate(String text, Language from, Language to) {
            translateCalls++;
            if (fail) throw new TranslationException("translation failed");
            return reply;
        }

        @Override
        public Optional<Language> detect(String text) {
            if (fail) throw new TranslationException("Detection failed");
            return Optional.ofNullable(detectedLanguage);
        }
    }
}
