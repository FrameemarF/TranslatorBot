package org.translatorBot.Handler;

import org.translatorBot.Model.AppKeyboard;

import java.util.List;

/**
 * Готовый ответ обработчика.
 * <p>
 * Обработчики только собирают ответ и не обращаются к платформе напрямую.
 * Отправкой занимается {@link Router} через {@code MessageSender}.
 *
 * @param chatId          идентификатор чата
 * @param text            текст сообщения или подпись к документу
 * @param keyboard        клавиатура или {@code null}
 * @param documentName    имя документа или {@code null}
 * @param documentContent содержимое документа или {@code null}
 * @param voices          части голосового ответа
 */
public record Reply(
        long chatId,
        String text,
        AppKeyboard keyboard,
        String documentName,
        byte[] documentContent,
        List<byte[]> voices
) {
    public Reply {
        voices = voices == null ? List.of() : List.copyOf(voices);
    }

    public Reply(long chatId, String text) {
        this(chatId, text, null, null, null, null);
    }

    public Reply(long chatId, String text, AppKeyboard keyboard) {
        this(chatId, text, keyboard, null, null, null);
    }

    /**
     * @return {@code true}, если ответ содержит документ
     */
    public boolean hasDocument() {
        return documentName != null;
    }

    /**
     * Добавляет документ к ответу.
     *
     * @param fileName имя файла
     * @param content  содержимое файла
     * @return новый ответ с документом
     */
    public Reply withDocument(String fileName, byte[] content) {
        return new Reply(chatId, text, keyboard, fileName, content, voices);
    }

    /**
     * Добавляет голосовые части к ответу.
     *
     * @param parts части аудио или {@code null}
     * @return новый ответ с голосом
     */
    public Reply withVoices(List<byte[]> parts) {
        return new Reply(chatId, text, keyboard, documentName, documentContent, parts);
    }
}
