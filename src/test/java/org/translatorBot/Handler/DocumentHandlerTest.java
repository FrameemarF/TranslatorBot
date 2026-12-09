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
import org.translatorBot.Platforms.FileDownloadException;
import org.translatorBot.Platforms.MessageSender;
import org.translatorBot.Service.Speech.SpeechSynthesisService;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;
import org.translatorBot.User.FakeUserRepository;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/**
 * Модульные тесты для {@link DocumentHandler}.
 */
class DocumentHandlerTest {

    private final long chatId = 100L;

    @TempDir
    Path tempDir;

    private FakeSender sender;
    private FakeTranslator translator;
    private FakeHistoryService history;
    private Ui ui;
    private DocumentHandler handler;
    private Session session;

    @BeforeEach
    void setUp() {
        sender = new FakeSender(tempDir);
        translator = new FakeTranslator();
        history = new FakeHistoryService();
        ui = new Ui();
        FakeUserRepository users = new FakeUserRepository();
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT, ZoneOffset.UTC);
        SpeechSynthesisService tts = (text, language) -> List.of();
        VoiceReplyPreparer voiceReply = new VoiceReplyPreparer(
                tts, users, Platform.TELEGRAM);
        handler = new DocumentHandler(sender, translator, ui, history,
                Platform.TELEGRAM, voiceReply);
        session = new Session();
        session.setSource(Language.RU);
        session.setTarget(Language.EN);
        session.setState(Session.State.WAITING_TEXT);
    }

    private UserMessage createDocumentMessage(String fileName, Long fileSize) {
        return new UserMessage(chatId, "doc-123", fileName, fileSize);
    }

    @Test
    void shouldRejectNonTxtFile() {
        UserMessage msg = createDocumentMessage("image.png", 100L);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileNotTxt, reply.text());
        Assertions.assertEquals(0, sender.downloadCalls);
    }

    @Test
    void shouldRejectFileWithoutName() {
        UserMessage msg = createDocumentMessage(null, 100L);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileNotTxt, reply.text());
    }

    @Test
    void shouldRejectTooBigFile() {
        long bigSize = DocumentHandler.MAX_FILE_BYTES + 1;
        UserMessage msg = createDocumentMessage("test.txt", bigSize);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileTooBig, reply.text());
        Assertions.assertEquals(0, sender.downloadCalls);
    }

    @Test
    void shouldRejectZeroSizeFile() {
        UserMessage msg = createDocumentMessage("test.txt", 0L);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileEmpty, reply.text());
        Assertions.assertEquals(0, sender.downloadCalls);
    }

    @Test
    void shouldHandleDownloadError() {
        sender.shouldThrowOnDownload = true;
        UserMessage msg = createDocumentMessage("test.txt", 100L);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileReadErr, reply.text());
    }

    @Test
    void shouldRejectFileWithBlankContent() {
        sender.downloadedBytes = "  \uFEFF \n ".getBytes(StandardCharsets.UTF_8);
        UserMessage msg = createDocumentMessage("test.txt", 100L);
        Reply reply = handler.handle(msg, session);
        Assertions.assertEquals(ui.fileEmpty, reply.text());
        Assertions.assertEquals(0, translator.translateCalls);
    }

    @Test
    void shouldTranslateFileAndBuildDocumentReply() {
        String fileContent = "Привет мир";
        sender.downloadedBytes = fileContent.getBytes(StandardCharsets.UTF_8);
        translator.result = "Hello world";
        UserMessage msg = createDocumentMessage("test.txt", 100L);

        Reply reply = handler.handle(msg, session);

        Assertions.assertEquals(1, sender.downloadCalls);
        Assertions.assertEquals("doc-123", sender.lastDownloadFileId);
        Assertions.assertEquals(1, translator.translateCalls);
        Assertions.assertEquals(fileContent, translator.lastText);
        Assertions.assertTrue(reply.hasDocument());
        Assertions.assertEquals("test_translated.txt", reply.documentName());
        Assertions.assertEquals("Hello world",
                new String(reply.documentContent(), StandardCharsets.UTF_8));
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
        Assertions.assertEquals(1, history.saveCalls);
        TranslationRecord saved = history.lastSaved;
        Assertions.assertEquals(MessageType.DOCUMENT, saved.materialType());
        Assertions.assertEquals("test.txt", saved.materialName());
        Assertions.assertEquals(fileContent, saved.sourceText());
        Assertions.assertEquals("Hello world", saved.translatedText());
    }

    /** Если история недоступна, файл отправляется с предупреждением. */
    @Test
    void shouldWarnWhenHistoryIsUnavailable() {
        sender.downloadedBytes = "Привет".getBytes(StandardCharsets.UTF_8);
        translator.result = "Hello";
        history.fail = true;
        UserMessage msg = createDocumentMessage("test.txt", 100L);

        Reply reply = handler.handle(msg, session);

        Assertions.assertTrue(reply.hasDocument());
        Assertions.assertTrue(reply.text().contains(ui.historySaveFailed));
    }

    @Test
    void shouldHandleTranslationError() {
        sender.downloadedBytes = "Привет".getBytes(StandardCharsets.UTF_8);
        translator.shouldThrow = true;
        UserMessage msg = createDocumentMessage("test.txt", 100L);

        Reply reply = handler.handle(msg, session);

        Assertions.assertEquals(ui.translateErr, reply.text());
        Assertions.assertFalse(reply.hasDocument());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    /** Заглушка отправителя: умеет только скачивать файлы. */
    private static class FakeSender implements MessageSender {
        private final Path tempDir;
        int downloadCalls;
        String lastDownloadFileId;
        byte[] downloadedBytes = new byte[0];
        boolean shouldThrowOnDownload = false;

        FakeSender(Path tempDir) {
            this.tempDir = tempDir;
        }

        @Override
        public void send(long chatId, String text) {}

        @Override
        public void send(long chatId, String text, AppKeyboard keyboard) {}

        @Override
        public Path download(String fileId) {
            downloadCalls++;
            lastDownloadFileId = fileId;
            if (shouldThrowOnDownload) {
                throw new FileDownloadException("Download failed", new IOException("test"));
            }
            try {
                Path file = tempDir.resolve("download-" + downloadCalls + ".txt");
                Files.write(file, downloadedBytes);
                return file;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        public void sendDocument(long chatId, String fileName, byte[] content,
                                 String caption, AppKeyboard keyboard) {}

        @Override
        public void ackCallback(String callbackId) {}

        @Override
        public void sendVoice(long chatId, byte[] audio, String fileName) {}
    }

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
        public Optional<Language> detect(String text) {
            if (shouldThrow) throw new TranslationException("Detection failed");
            return Optional.ofNullable(detectedLanguage);
        }
    }
}
