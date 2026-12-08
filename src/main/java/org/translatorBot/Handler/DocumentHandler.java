package org.translatorBot.Handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.History.HistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.FileDownloader;
import org.translatorBot.Platforms.FileDownloadException;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/**
 * Перевод файла .txt: в ответ приходит файл name_translated.txt.
 */
public class DocumentHandler {
    /** Максимально допустимый размер файла в байтах (5 МБ). */
    static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    /** Логгер обработчика. */
    private final Logger log = LoggerFactory.getLogger(getClass());

    private final FileDownloader downloader;
    private final TranslationService translator;
    private final Ui ui;
    private final HistoryService history;
    private final Platform platform;
    private final VoiceReplyPreparer voiceReply;

    /**
     * @param downloader загрузка входящих файлов
     * @param translator сервис перевода
     * @param ui         тексты интерфейса
     * @param history    история переводов
     * @param platform   платформа пользователя
     * @param voiceReply озвучивание перевода
     */
    public DocumentHandler(FileDownloader downloader, TranslationService translator, Ui ui,
                           HistoryService history, Platform platform,
                           VoiceReplyPreparer voiceReply) {
        this.downloader = downloader;
        this.translator = translator;
        this.ui = ui;
        this.history = history;
        this.platform = platform;
        this.voiceReply = voiceReply;
    }

    /**
     * Обрабатывает файл: проверяет формат, скачивает, переводит и возвращает ответ.
     *
     * @param message входящее сообщение с файлом
     * @param session сессия с выбранными языками
     * @return ответ с переведённым файлом
     */
    public Reply handle(UserMessage message, Session session) {
        long chatId = message.chatId();
        String name = message.fileName();
        Long size = message.fileSize();

        if (name == null || !name.toLowerCase().endsWith(".txt")) {
            return new Reply(chatId, ui.fileNotTxt);
        }
        if (size != null && size > MAX_FILE_BYTES) {
            return new Reply(chatId, ui.fileTooBig);
        }
        if (size != null && size == 0) {
            return new Reply(chatId, ui.fileEmpty);
        }

        Path downloaded = null;
        try {
            downloaded = downloader.download(message.fileId());
            String text = Files.readString(downloaded, StandardCharsets.UTF_8)
                    .replace("\uFEFF", "")
                    .strip();

            if (text.isEmpty()) {
                return new Reply(chatId, ui.fileEmpty);
            }
            if (text.length() > TranslationService.MAX_TEXT_LENGTH) {
                return new Reply(chatId, ui.tooLong);
            }

            String result = translator.translate(text, session.getSource(), session.getTarget());
            String base = name.substring(0, name.length() - 4);

            List<byte[]> voice = voiceReply.prepare(message.accountId(), result, session.getTarget());
            boolean saved = history.save(platform, message.accountId(), record(session, message, text, result));
            String caption = ui.fileReady;
            if (!saved) {
                caption += "\n" + ui.historySaveFailed;
            }
            if (voice != null && voice.isEmpty()) {
                caption += "\n" + ui.ttsFailed;
            }
            return new Reply(chatId, caption, ui.afterTranslation())
                    .withDocument(base + "_translated.txt", result.getBytes(StandardCharsets.UTF_8))
                    .withVoices(voice);
        } catch (FileDownloadException | IOException e) {
            log.error("File read failed for chat {}", chatId, e);
            return new Reply(chatId, ui.fileReadErr);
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
     * @param message    сообщение
     * @param sourceText исходный текст
     * @param translated перевод
     * @return запись истории
     */
    private TranslationRecord record(Session session, UserMessage message,
                                     String sourceText, String translated) {
        return new TranslationRecord(MessageType.DOCUMENT, session.getSource(), session.getTarget(),
                sourceText, translated, message.fileName(), Instant.now());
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
