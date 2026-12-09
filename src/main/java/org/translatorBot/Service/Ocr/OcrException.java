package org.translatorBot.Service.Ocr;

/**
 * Общая ошибка распознавания текста на изображении.
 */
public class OcrException extends RuntimeException {

    /**
     * @param message описание ошибки
     */
    public OcrException(String message) {
        super(message);
    }

    /**
     * @param message описание ошибки
     * @param cause   исходная причина
     */
    public OcrException(String message, Throwable cause) {
        super(message, cause);
    }
}
