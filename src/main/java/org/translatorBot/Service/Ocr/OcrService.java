package org.translatorBot.Service.Ocr;

import org.translatorBot.Language;

/**
 * Сервис распознавания текста на изображениях (optical character recognition).
 */
public interface OcrService {

    /**
     * Распознаёт текст на изображении.
     *
     * @param image    байты изображения
     * @param fileName имя файла (расширение подсказывает формат)
     * @param language язык текста на изображении
     * @return распознанный непустой текст
     * @throws OcrUnrecognizedException если текст на изображении не найден
     * @throws OcrUnavailableException  если сервис недоступен или вернул ошибку
     */
    String recognize(byte[] image, String fileName, Language language);
}
