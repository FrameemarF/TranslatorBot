package org.translatorBot.Platforms.Telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Document;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Voice;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.translatorBot.Model.AppButton;
import org.translatorBot.Model.AppKeyboard;
import org.translatorBot.Model.ImageFormat;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserCallback;
import org.translatorBot.Model.UserMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Преобразует объекты Telegram API в универсальные доменные модели
 * и обратно. Изолирует зависимость от библиотеки Telegram.
 */
public class TelegramMapper {
    /** Логгер маппера. */
    private final Logger log = LoggerFactory.getLogger(getClass());
    /** Проверка графического формата вложений. */
    private final ImageFormat imageFormat = new ImageFormat();

    /**
     * Преобразует сообщение Telegram в универсальное входящее сообщение.
     *
     * @param msg сообщение от Telegram
     * @return универсальное сообщение или {@link Optional#empty()},
     *         если тип не поддерживается
     */
    public Optional<UserMessage> toUserMessage(Message msg) {
        long chatId = msg.getChatId();
        long accountId = msg.getFrom() == null ? chatId : msg.getFrom().getId();
        String userName = msg.getFrom() == null ? null : msg.getFrom().getUserName();

        if (msg.hasText()) {
            return Optional.of(new UserMessage(chatId, accountId, msg.getText())
                    .withUserName(userName));
        }
        if (msg.hasPhoto()) {
            return Optional.of(fromPhoto(chatId, accountId, msg.getPhoto(), userName));
        }
        if (msg.hasDocument()) {
            Document doc = msg.getDocument();
            if (imageFormat.supports(doc.getFileName())) {
                return Optional.of(new UserMessage(chatId, accountId, MessageType.PHOTO,
                        null, doc.getFileId(), doc.getFileName(), doc.getFileSize(),
                        null, userName));
            }
            return Optional.of(new UserMessage(chatId, accountId,
                    doc.getFileId(), doc.getFileName(), doc.getFileSize())
                    .withUserName(userName));
        }
        if (msg.hasVoice()) {
            Voice voice = msg.getVoice();
            return Optional.of(new UserMessage(chatId, accountId,
                    voice.getFileId(), voice.getDuration())
                    .withUserName(userName));
        }

        log.warn("Unsupported message type from chat {}", chatId);
        return Optional.empty();
    }

    /**
     * Создаёт универсальное сообщение по фотографии Telegram.
     * Берётся самый крупный вариант из списка размеров.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта пользователя
     * @param photos    варианты размера фотографии
     * @param userName  имя пользователя
     * @return сообщение с изображением
     */
    private UserMessage fromPhoto(long chatId, long accountId, List<PhotoSize> photos,
                                  String userName) {
        PhotoSize photo = photos.get(photos.size() - 1);
        Long size = photo.getFileSize() == null ? null : photo.getFileSize().longValue();
        return new UserMessage(chatId, accountId, MessageType.PHOTO, null,
                photo.getFileId(), "photo.jpg", size, null, userName);
    }

    /**
     * Преобразует нажатие кнопки Telegram в универсальный callback.
     *
     * @param q запрос от Telegram
     * @return универсальный callback
     */
    public UserCallback toUserCallback(CallbackQuery q) {
        long chatId = q.getMessage().getChatId();
        long accountId = q.getFrom() == null ? chatId : q.getFrom().getId();
        String callbackId = q.getId();
        String data = q.getData();
        return new UserCallback(chatId, accountId, callbackId, data);
    }

    /**
     * Преобразует универсальную клавиатуру в разметку клавиатуры Telegram.
     *
     * @param keyboard универсальная клавиатура
     * @return разметка Telegram или {@code null}, если клавиатуры нет
     */
    public InlineKeyboardMarkup toTelegramKeyboard(AppKeyboard keyboard) {
        if (keyboard == null) {
            return null;
        }

        List<InlineKeyboardRow> telegramRows = new ArrayList<>();
        for (List<AppButton> appRow : keyboard.rows()) {
            InlineKeyboardRow telegramRow = new InlineKeyboardRow();
            for (AppButton appButton : appRow) {
                telegramRow.add(InlineKeyboardButton.builder()
                        .text(appButton.text())
                        .callbackData(appButton.callbackData())
                        .build());
            }
            telegramRows.add(telegramRow);
        }

        return InlineKeyboardMarkup.builder().keyboard(telegramRows).build();
    }
}
