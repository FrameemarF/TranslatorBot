package org.translatorBot.Config;

import java.util.Optional;

/**
 * Источник значений конфигурации по строковому ключу.
 * <p>
 * Реализации могут читать файл свойств, переменные окружения или обычную
 * карту. Пустые значения считаются отсутствующими.
 */
public interface ConfigSource {

    /**
     * Ищет значение ключа.
     *
     * @param key полное имя ключа, например {@code bot.token}
     * @return непустое значение или {@link Optional#empty()}, если ключ не задан
     */
    Optional<String> find(String key);
}
