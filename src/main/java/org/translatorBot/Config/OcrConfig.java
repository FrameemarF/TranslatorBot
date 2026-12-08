package org.translatorBot.Config;

/**
 * Настройки сервиса распознавания текста на изображениях.
 *
 * @param url базовый адрес OCR-сервиса
 */
public record OcrConfig(String url) {
}
