package org.translatorBot.Config;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Собирает конфигурацию модуля по её описанию.
 * <p>
 * Для каждого ключа проверяются значения в порядке приоритета:
 * <ol>
 *     <li>{@code <модуль>.<ключ>} — переопределение для конкретного модуля;</li>
 *     <li>глобальный ключ {@link ConfigKey#globalKey()};</li>
 *     <li>значение по умолчанию.</li>
 * </ol>
 * Если обязательный ключ так и не найден, привязка сразу завершается ошибкой
 * {@link ConfigException}, поэтому проблема видна при старте приложения.
 */
public class ConfigBinder {

    /** Источник всех значений конфигурации. */
    private final ConfigSource source;

    /**
     * @param source источник значений конфигурации
     */
    public ConfigBinder(ConfigSource source) {
        this.source = source;
    }

    /**
     * Собирает конфигурацию модуля.
     *
     * @param spec описание модуля
     * @return готовые значения только для объявленных ключей
     * @throws ConfigException если не найден обязательный ключ
     */
    public ModuleConfig bind(ConfigSpec spec) {
        Map<String, String> values = new HashMap<>();
        for (ConfigKey key : spec.keys()) {
            String value = resolve(spec.module(), key);
            if (value != null) {
                values.put(key.name(), value);
            }
        }
        return new ModuleConfig(spec, values);
    }

    /**
     * Находит значение ключа с учётом переопределений.
     *
     * @param module имя модуля
     * @param key    описание ключа
     * @return значение или {@code null} для необязательного ключа без значения
     * @throws ConfigException если обязательный ключ не найден
     */
    private String resolve(String module, ConfigKey key) {
        Optional<String> value = source.find(module + "." + key.name());
        if (value.isEmpty()) {
            value = source.find(key.globalKey());
        }
        if (value.isPresent()) {
            return value.get();
        }
        if (key.defaultValue() != null) {
            return key.defaultValue();
        }
        if (key.required()) {
            throw new ConfigException("Missing required config key '" + key.name()
                    + "' for module '" + module + "' (global key: '"
                    + key.globalKey() + "')");
        }
        return null;
    }
}
