package org.translatorBot.Config;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Загружает конфигурацию из {@code application.properties} в classpath.
 */
public class ConfigLoader {

    /**
     * Читает файл свойств.
     *
     * @return карта «ключ → значение» (пустая, если файла нет)
     * @throws ConfigException если файл есть, но не читается
     */
    public Map<String, String> load() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("application.properties")) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException e) {
            throw new ConfigException("Failed to load application.properties: "
                    + e.getMessage());
        }

        Map<String, String> values = new HashMap<>();
        for (String name : properties.stringPropertyNames()) {
            values.put(name, properties.getProperty(name));
        }
        return values;
    }
}
