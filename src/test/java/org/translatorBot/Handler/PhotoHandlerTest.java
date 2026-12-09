package org.translatorBot.Handler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.translatorBot.History.FakeHistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Language;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.FileDownloadException;
import org.translatorBot.Platforms.FileDownloader;
import org.translatorBot.Service.Ocr.OcrService;
import org.translatorBot.Service.Ocr.OcrUnavailableException;
import org.translatorBot.Service.Ocr.OcrUnrecognizedException;
import org.translatorBot.Service.Speech.SpeechSynthesisService;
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
 * Модульные тесты для {@link PhotoHandler}.
 */
class PhotoHandlerTest {

    private final long chatId = 100L;
    private final String fileId = "photo-file-id";

    @TempDir
    Path tempDir;

    private FakeDownloader downloader;
    private FakeOcr ocr;
    private FakeTranslator translator;
    private FakeHistoryService history;
    private Ui ui;
    private FakeUserRepository users;
    private SpeechSynthesisService tts;
    private PhotoHandler handler;
    private Session session;

    @BeforeEach
    void setUp() {
        downloader = new FakeDownloader(tempDir);
        ocr = new FakeOcr();
        translator = new FakeTranslator();
        history = new FakeHistoryService();
        ui = new Ui();
        users = new FakeUserRepository();
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT, ZoneOffset.UTC);
        tts = (text, language) -> List.of();
        VoiceReplyPreparer voiceReply = new VoiceReplyPreparer(tts, users, Platform.TELEGRAM);
        handler = new PhotoHandler(downloader, ocr, translator, ui, history,
                Platform.TELEGRAM, voiceReply);
        session = new Session();
        session.setState(Session.State.WAITING_TEXT);
        session.setSource(Language.RU);
        session.setTarget(Language.EN);
    }

    private UserMessage photo(String fileName, Long size) {
        return new UserMessage(chatId, chatId, MessageType.PHOTO, null,
                fileId, fileName, size, null, null);
    }

    @Test
    void successfulPhotoIsRecognizedTranslatedAndSaved() {
        Reply reply = handler.handle(photo("photo.jpg", 100L), session);

        Assertions.assertEquals(ui.photoRecognized("Привет, мир") + "\n"
                + ui.translation("Hello, world"), reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
        Assertions.assertEquals(1, ocr.calls);
        Assertions.assertEquals(1, history.saveCalls);

        TranslationRecord saved = history.lastSaved;
        Assertions.assertEquals(MessageType.PHOTO, saved.materialType());
        Assertions.assertEquals("Привет, мир", saved.sourceText());
        Assertions.assertEquals("Hello, world", saved.translatedText());
    }

    @Test
    void unsupportedImageFormatIsRejectedWithoutDownload() {
        Reply reply = handler.handle(photo("notes.txt", 100L), session);

        Assertions.assertEquals(ui.imageNotSupported, reply.text());
        Assertions.assertEquals(0, downloader.downloadCalls);
    }

    @Test
    void tooLargeImageIsRejectedWithoutDownload() {
        Reply reply = handler.handle(photo("photo.jpg", PhotoHandler.MAX_IMAGE_BYTES + 1), session);

        Assertions.assertEquals(ui.imageTooBig, reply.text());
        Assertions.assertEquals(0, downloader.downloadCalls);
    }

    @Test
    void emptyRecognizedTextShowsHint() {
        ocr.error = new OcrUnrecognizedException();

        Reply reply = handler.handle(photo("photo.png", 100L), session);

        Assertions.assertEquals(ui.ocrUnrecognized, reply.text());
        Assertions.assertEquals(0, history.saveCalls);
    }

    @Test
    void unavailableOcrShowsUnavailableMessage() {
        ocr.error = new OcrUnavailableException("ocr is down");

        Reply reply = handler.handle(photo("photo.png", 100L), session);

        Assertions.assertEquals(ui.ocrUnavailable, reply.text());
        Assertions.assertEquals(Session.State.WAITING_TEXT, session.getState());
    }

    @Test
    void downloadFailureShowsUnavailableMessage() {
        downloader.error = new FileDownloadException("download failed");

        Reply reply = handler.handle(photo("photo.jpeg", 100L), session);

        Assertions.assertEquals(ui.ocrUnavailable, reply.text());
    }

    @Test
    void translationFailureShowsTranslateError() {
        translator.fail = true;

        Reply reply = handler.handle(photo("photo.jpg", 100L), session);

        Assertions.assertEquals(ui.translateErr, reply.text());
    }

    @Test
    void voiceIsAttachedInTextAndVoiceMode() {
        users.profile = new UserProfile("Илья", Instant.now(), Language.EN,
                ResponseMode.TEXT_AND_VOICE, ZoneOffset.UTC);
        tts = (text, language) -> List.of(new byte[]{1, 2, 3});
        VoiceReplyPreparer voiceReply = new VoiceReplyPreparer(tts, users, Platform.TELEGRAM);
        handler = new PhotoHandler(downloader, ocr, translator, ui, history,
                Platform.TELEGRAM, voiceReply);

        Reply reply = handler.handle(photo("photo.jpg", 100L), session);

        Assertions.assertEquals(1, reply.voices().size());
    }

    private class FakeDownloader implements FileDownloader {
        /** Каталог для временных файлов. */
        private final Path tempDir;
        /** Содержимое скачанного файла. */
        byte[] content = new byte[]{1, 2, 3};
        /** Ошибка скачивания или {@code null}. */
        RuntimeException error;
        /** Количество вызовов скачивания. */
        int downloadCalls = 0;

        FakeDownloader(Path tempDir) {
            this.tempDir = tempDir;
        }

        @Override
        public Path download(String fileId) {
            downloadCalls++;
            if (error != null) {
                throw error;
            }
            try {
                Path file = tempDir.resolve("photo-" + downloadCalls + ".jpg");
                Files.write(file, content);
                return file;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private class FakeOcr implements OcrService {
        /** Распознанный текст. */
        String reply = "Привет, мир";
        /** Ошибка распознавания или {@code null}. */
        RuntimeException error;
        /** Количество вызовов распознавания. */
        int calls = 0;

        @Override
        public String recognize(byte[] image, String fileName, Language language) {
            calls++;
            if (error != null) {
                throw error;
            }
            return reply;
        }
    }

    private class FakeTranslator implements TranslationService {
        /** Переведённый текст. */
        String reply = "Hello, world";
        /** Признак ошибки перевода. */
        boolean fail = false;

        @Override
        public String translate(String text, Language from, Language to) {
            if (fail) {
                throw new TranslationException("translation failed");
            }
            return reply;
        }

        @Override
        public Optional<Language> detect(String text) {
            return Optional.of(Language.RU);
        }
    }
}
