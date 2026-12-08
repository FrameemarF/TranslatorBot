package org.translatorBot.Config;

/**
 * Описание одного ключа, который нужен модулю.
 *
 * @param name         имя ключа внутри модуля, например {@code url}
 * @param globalKey    глобальный ключ, например {@code libretranslate.url}
 * @param required     {@code true}, если без значения приложение не должно стартовать
 * @param defaultValue значение по умолчанию или {@code null}
 */
public record ConfigKey(String name, String globalKey, boolean required, String defaultValue) {

    /**
     * Проверяет, что имена ключей заполнены.
     */
    public ConfigKey {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Config key name must not be blank");
        }
        if (globalKey == null || globalKey.isBlank()) {
            throw new IllegalArgumentException("Global config key must not be blank");
        }
    }

    /**
     * Создаёт необязательный ключ без значения по умолчанию.
     *
     * @param name      имя ключа внутри модуля
     * @param globalKey глобальный ключ
     */
    public ConfigKey(String name, String globalKey) {
        this(name, globalKey, false, null);
    }

    /**
     * Создаёт необязательный ключ со значением по умолчанию.
     *
     * @param name         имя ключа внутри модуля
     * @param globalKey    глобальный ключ
     * @param defaultValue значение по умолчанию
     */
    public ConfigKey(String name, String globalKey, String defaultValue) {
        this(name, globalKey, false, defaultValue);
    }
}
