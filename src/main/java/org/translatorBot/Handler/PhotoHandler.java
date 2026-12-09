package org.translatorBot.Handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.History.HistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Model.ImageFormat;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.FileDownloadException;
import org.translatorBot.Platforms.FileDownloader;
import org.translatorBot.Service.Ocr.OcrService;
import org.translatorBot.Service.Ocr.OcrUnavailableException;
import org.translatorBot.Service.Ocr.OcrUnrecognizedException;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/**
 * Обработчик изображений: скачать, распознать текст, перевести и ответить.
 */
public class PhotoHandler {
    /** Максимально допустимый размер изображения в байтах (5 МБ). */
    static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    /** Логгер обработчика. */
    private final Logger log = LoggerFactory.getLogger(getClass());
    /** Проверка графического формата. */
    private final ImageFormat imageFormat = new ImageFormat();
    /** Загрузка входящих файлов. */
    private final FileDownloader downloader;
    /** Сервис распознавания текста. */
    private final OcrService ocr;
    /** Сервис перевода. */
    private final TranslationService translator;
    /** Тексты интерфейса. */
    private final Ui ui;
    /** История переводов. */
    private final HistoryService history;
    /** Платформа пользователя. */
    private final Platform platform;
    /** Озвучивание перевода. */
    private final VoiceReplyPreparer voiceReply;

    /**
     * @param downloader загрузка входящих файлов
     * @param ocr        сервис распознавания текста
     * @param translator сервис перевода
     * @param ui         тексты интерфейса
     * @param history    история переводов
     * @param platform   платформа пользователя
     * @param voiceReply озвучивание перевода
     */
    public PhotoHandler(FileDownloader downloader, OcrService ocr,
                        TranslationService translator, Ui ui, HistoryService history,
                        Platform platform, VoiceReplyPreparer voiceReply) {
        this.downloader = downloader;
        this.ocr = ocr;
        this.translator = translator;
        this.ui = ui;
        this.history = history;
        this.platform = platform;
        this.voiceReply = voiceReply;
    }

    /**
     * Обрабатывает изображение: проверяет формат и размер, распознаёт текст,
     * переводит его и возвращает ответ.
     *
     * @param message входящее сообщение с изображением
     * @param session сессия с выбранными языками
     * @return ответ с распознанным текстом и переводом
     */
    public Reply handle(UserMessage message, Session session) {
        long chatId = message.chatId();
        String name = message.fileName();
        Long size = message.fileSize();

        if (!imageFormat.supports(name)) {
            return new Reply(chatId, ui.imageNotSupported);
        }
        if (size != null && size > MAX_IMAGE_BYTES) {
            return new Reply(chatId, ui.imageTooBig);
        }

        Path downloaded = null;
        try {
            downloaded = downloader.download(message.fileId());
            byte[] image = Files.readAllBytes(downloaded);
            if (image.length > MAX_IMAGE_BYTES) {
                return new Reply(chatId, ui.imageTooBig);
            }
            if (image.length == 0) {
                return new Reply(chatId, ui.ocrUnrecognized);
            }

            String recognized = ocr.recognize(image, name, session.getSource());
            if (recognized == null || recognized.isBlank()) {
                return new Reply(chatId, ui.ocrUnrecognized);
            }
            if (recognized.length() > TranslationService.MAX_TEXT_LENGTH) {
                return new Reply(chatId, ui.tooLong);
            }

            String result = translator.translate(recognized,
                    session.getSource(), session.getTarget());
            List<byte[]> voice = voiceReply.prepare(message.accountId(), result,
                    session.getTarget());
            boolean saved = history.save(platform, message.accountId(),
                    record(session, recognized, result));

            String reply = ui.photoRecognized(recognized) + "\n" + ui.translation(result);
            if (!saved) {
                reply += "\n" + ui.historySaveFailed;
            }
            if (voice != null && voice.isEmpty()) {
                reply += "\n" + ui.ttsFailed;
            }
            return new Reply(chatId, reply, ui.afterTranslation()).withVoices(voice);
        } catch (OcrUnrecognizedException e) {
            return new Reply(chatId, ui.ocrUnrecognized);
        } catch (OcrUnavailableException e) {
            log.error("OCR failed for chat {}", chatId, e);
            return new Reply(chatId, ui.ocrUnavailable);
        } catch (FileDownloadException | IOException e) {
            log.error("Image download failed for chat {}", chatId, e);
            return new Reply(chatId, ui.ocrUnavailable);
        } catch (TranslationException e) {
            log.error("Translation failed for chat {}", chatId, e);
            return new Reply(chatId, ui.translateErr);
        } finally {
            deleteQuietly(downloaded);
        }
    }

    /**
     * Создаёт запись истории.
     *
     * @param session    сессия
     * @param sourceText распознанный текст
     * @param translated перевод
     * @return запись истории
     */
    private TranslationRecord record(Session session, String sourceText, String translated) {
        return new TranslationRecord(MessageType.PHOTO, session.getSource(),
                session.getTarget(), sourceText, translated, null, Instant.now());
    }

    /**
     * Удаляет временный файл, не мешая основному сценарию.
     *
     * @param path путь или {@code null}
     */
    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Failed to delete temporary file {}", path, e);
        }
    }
}
