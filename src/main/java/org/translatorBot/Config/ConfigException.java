package org.translatorBot.Config;

/**
 * Ошибка конфигурации приложения: отсутствует обязательный ключ или модуль
 * пытается прочитать ключ, который не объявлял.
 */
public class ConfigException extends RuntimeException {

    /**
     * @param message описание ошибки
     */
    public ConfigException(String message) {
        super(message);
    }
}
