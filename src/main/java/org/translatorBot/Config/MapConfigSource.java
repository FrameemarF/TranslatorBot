package org.translatorBot.Config;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Источник конфигурации поверх обычной карты «ключ → значение».
 * Используется для файла свойств и в тестах.
 */
public class MapConfigSource implements ConfigSource {

    /** Значения конфигурации. */
    private final Map<String, String> values;

    /**
     * @param values значения конфигурации
     */
    public MapConfigSource(Map<String, String> values) {
        this.values = new HashMap<>(values);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> find(String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.trim());
    }
}
