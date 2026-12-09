package org.translatorBot.Service.Ocr;

/**
 * Сервис распознавания текста недоступен или вернул ошибку.
 */
public class OcrUnavailableException extends OcrException {

    /**
     * @param message описание ошибки
     */
    public OcrUnavailableException(String message) {
        super(message);
    }

    /**
     * @param message описание ошибки
     * @param cause   исходная причина
     */
    public OcrUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
