package org.translatorBot.Config;

import java.util.List;

/**
 * Описание конфигурации модуля: имя модуля и набор нужных ему ключей.
 * <p>
 * По этому описанию {@link ConfigBinder} собирает {@link ModuleConfig}
 * автоматически, без ручного чтения отдельных свойств.
 *
 * @param module имя модуля, например {@code telegram}
 * @param keys   объявленные ключи модуля
 */
public record ConfigSpec(String module, List<ConfigKey> keys) {

    /**
     * Проверяет имя модуля и делает список ключей неизменяемым.
     */
    public ConfigSpec {
        if (module == null || module.isBlank()) {
            throw new IllegalArgumentException("Module name must not be blank");
        }
        keys = List.copyOf(keys);
    }

    /**
     * Проверяет, объявлен ли ключ в этом модуле.
     *
     * @param name имя ключа внутри модуля
     * @return {@code true}, если ключ объявлен
     */
    public boolean declares(String name) {
        for (ConfigKey key : keys) {
            if (key.name().equals(name)) {
                return true;
            }
        }
        return false;
    }
}
