package org.translatorBot.Config;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Источник конфигурации из переменных окружения.
 * <p>
 * Ключ {@code speech.groq-api-key} превращается в переменную
 * {@code SPEECH_GROQ_API_KEY}: точки и дефисы заменяются подчёркиваниями,
 * буквы переводятся в верхний регистр.
 */
public class EnvironmentConfigSource implements ConfigSource {

    /** Переменные окружения. */
    private final Map<String, String> environment;

    /**
     * Создаёт источник поверх текущего окружения процесса.
     */
    public EnvironmentConfigSource() {
        this(System.getenv());
    }

    /**
     * Создаёт источник поверх заданной карты. Удобно для тестов.
     *
     * @param environment переменные окружения
     */
    public EnvironmentConfigSource(Map<String, String> environment) {
        this.environment = Map.copyOf(environment);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<String> find(String key) {
        String value = environment.get(environmentName(key));
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value.trim());
    }

    /**
     * Переводит ключ конфигурации в имя переменной окружения.
     *
     * @param key ключ конфигурации
     * @return имя переменной в верхнем регистре
     */
    private String environmentName(String key) {
        return key.toUpperCase(Locale.ROOT)
                .replace('.', '_')
                .replace('-', '_');
    }
}
