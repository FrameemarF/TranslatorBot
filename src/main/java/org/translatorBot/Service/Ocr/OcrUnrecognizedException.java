package org.translatorBot.Service.Ocr;

/**
 * На изображении не найден непустой текст.
 */
public class OcrUnrecognizedException extends OcrException {

    /**
     * Создаёт ошибку распознавания.
     */
    public OcrUnrecognizedException() {
        super("No text recognized on image");
    }
}
