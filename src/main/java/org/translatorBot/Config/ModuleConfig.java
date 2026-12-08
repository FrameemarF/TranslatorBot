package org.translatorBot.Config;

import java.util.Map;

/**
 * Готовая конфигурация одного модуля.
 * <p>
 * Модуль видит только объявленные им ключи: обращение к чужому ключу
 * выбрасывает {@link ConfigException}. Значения уже разрешены с учётом
 * переопределений модуля и значений по умолчанию.
 */
public class ModuleConfig {

    /** Описание модуля. */
    private final ConfigSpec spec;
    /** Разрешённые значения по именам ключей модуля. */
    private final Map<String, String> values;

    /**
     * @param spec   описание модуля
     * @param values разрешённые значения
     */
    public ModuleConfig(ConfigSpec spec, Map<String, String> values) {
        this.spec = spec;
        this.values = Map.copyOf(values);
    }

    /**
     * Возвращает значение объявленного ключа.
     *
     * @param key имя ключа внутри модуля
     * @return значение или {@code null}, если необязательный ключ не задан
     * @throws ConfigException если ключ не объявлен модулем
     */
    public String text(String key) {
        if (!spec.declares(key)) {
            throw new ConfigException("Key '" + key + "' is not declared for module '"
                    + spec.module() + "'");
        }
        return values.get(key);
    }

    /**
     * @param key имя ключа внутри модуля
     * @return {@code true}, если для ключа есть значение
     */
    public boolean has(String key) {
        return values.containsKey(key);
    }

    /** @return имя модуля */
    public String module() {
        return spec.module();
    }
}
