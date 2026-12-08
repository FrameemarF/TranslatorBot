package org.translatorBot.Handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.History.HistoryService;
import org.translatorBot.History.Platform;
import org.translatorBot.History.TranslationRecord;
import org.translatorBot.Language;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.FileDownloader;
import org.translatorBot.Platforms.FileDownloadException;
import org.translatorBot.Service.Speech.SpeechRecognitionException;
import org.translatorBot.Service.Speech.SpeechRecognitionService;
import org.translatorBot.Service.Speech.SpeechUnrecognizedException;
import org.translatorBot.Service.Translation.TranslationException;
import org.translatorBot.Service.Translation.TranslationService;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Обработчик голосовых сообщений: скачать, распознать, перевести, ответить.
 */
public class VoiceHandler {
    /** Максимально допустимая длительность голосового в секундах. */
    static final int MAX_DURATION_SECONDS = 30;

    /** Логгер обработчика. */
    private final Logger log = LoggerFactory.getLogger(getClass());

    private final FileDownloader downloader;
    private final SpeechRecognitionService speech;
    private final TranslationService translator;
    private final Ui ui;
    private final HistoryService history;
    private final Platform platform;
    private final VoiceReplyPreparer voiceReply;

    /**
     * @param downloader загрузка входящих файлов
     * @param speech     сервис распознавания речи
     * @param translator сервис перевода
     * @param ui         тексты интерфейса
     * @param history    история переводов
     * @param platform   платформа пользователя
     * @param voiceReply озвучивание перевода
     */
    public VoiceHandler(FileDownloader downloader, SpeechRecognitionService speech,
                        TranslationService translator, Ui ui, HistoryService history,
                        Platform platform, VoiceReplyPreparer voiceReply) {
        this.downloader = downloader;
        this.speech = speech;
        this.translator = translator;
        this.ui = ui;
        this.history = history;
        this.platform = platform;
        this.voiceReply = voiceReply;
    }

    /**
     * Обрабатывает голосовое сообщение.
     *
     * @param message входящее сообщение
     * @param session сессия с выбранными языками
     * @return ответ с переводом
     */
    public Reply handle(UserMessage message, Session session) {
        long chatId = message.chatId();
        Integer duration = message.voiceDuration();

        if (duration != null && duration > MAX_DURATION_SECONDS) {
            return new Reply(chatId, ui.voiceTooLong);
        }
        if (duration == null || duration == 0) {
            return new Reply(chatId, ui.speechUnrecognized);
        }

        String recognized;
        Path audio = null;
        try {
            audio = downloader.download(message.fileId());
            byte[] bytes = Files.readAllBytes(audio);
            recognized = speech.recognize(bytes, "voice.ogg", session.getSource());
            if (recognized == null || recognized.trim().isBlank()) {
                return new Reply(chatId, ui.speechUnrecognized);
            }
        } catch (SpeechUnrecognizedException e) {
            return new Reply(chatId, ui.speechUnrecognized);
        } catch (SpeechRecognitionException e) {
            log.error("Speech recognition failed for chat {}", chatId, e);
            return new Reply(chatId, ui.speechUnavailable);
        } catch (FileDownloadException | IOException e) {
            log.error("Voice download failed for chat {}", chatId, e);
            return new Reply(chatId, ui.speechUnavailable);
        } finally {
            deleteQuietly(audio);
        }

        try {
            Optional<Language> detected = translator.detect(recognized);
            if (detected.isPresent() && detected.get() != session.getSource()) {
                return new Reply(chatId, mismatch(detected.get(), session.getSource()));
            }

            String result = translator.translate(recognized,
                    session.getSource(), session.getTarget());
            List<byte[]> voice = voiceReply.prepare(message.accountId(), result, session.getTarget());
            boolean saved = history.save(platform, message.accountId(),
                    record(session, recognized, result));

            String reply = ui.recognized(recognized) + "\n" + ui.translation(result);
            if (!saved) {
                reply += "\n" + ui.historySaveFailed;
            }
            if (voice != null && voice.isEmpty()) {
                reply += "\n" + ui.ttsFailed;
            }
            return new Reply(chatId, reply, ui.afterTranslation()).withVoices(voice);
        } catch (TranslationException e) {
            log.error("Translation failed for chat {}", chatId, e);
            return new Reply(chatId, ui.translateErr);
        }
    }

    /**
     * Сообщает о несовпадении языка речи и выбранного источника.
     *
     * @param detected обнаруженный язык
     * @param expected выбранный язык
     * @return текст предупреждения
     */
    private String mismatch(Language detected, Language expected) {
        return "⚠️ Распознанный язык (" + detected.label
                + ") не совпадает с выбранным языком источника (" + expected.label
                + "). Пожалуйста, говори на правильном языке или выбери другой язык источника.";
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
        return new TranslationRecord(MessageType.VOICE, session.getSource(), session.getTarget(),
                sourceText, translated, null, Instant.now());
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
