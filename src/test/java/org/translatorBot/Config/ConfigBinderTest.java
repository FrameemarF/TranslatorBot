package org.translatorBot.Config;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

/**
 * Тесты собственной системы конфигурации: переопределения, изоляция ключей,
 * значения по умолчанию, проверка обязательных ключей и приоритет источников.
 */
class ConfigBinderTest {

    private ConfigBinder binder(Map<String, String> values) {
        return new ConfigBinder(new MapConfigSource(values));
    }

    private ConfigSpec translationSpec(boolean required) {
        return new ConfigSpec("translation", List.of(
                new ConfigKey("url", "libretranslate.url", required, null)));
    }

    @Test
    void moduleValueOverridesGlobalValue() {
        ModuleConfig config = binder(Map.of(
                "translation.url", "http://module:5000",
                "libretranslate.url", "http://global:5000")).bind(translationSpec(true));

        Assertions.assertEquals("http://module:5000", config.text("url"));
    }

    @Test
    void globalValueIsUsedWhenModuleValueIsMissing() {
        ModuleConfig config = binder(Map.of(
                "libretranslate.url", "http://global:5000")).bind(translationSpec(true));

        Assertions.assertEquals("http://global:5000", config.text("url"));
    }

    @Test
    void defaultIsUsedWhenNoValueIsConfigured() {
        ConfigSpec spec = new ConfigSpec("database", List.of(
                new ConfigKey("url", "database.url", "jdbc:postgresql://localhost/test")));

        ModuleConfig config = binder(Map.of()).bind(spec);

        Assertions.assertEquals("jdbc:postgresql://localhost/test", config.text("url"));
    }

    @Test
    void missingRequiredKeyFailsAtBindTime() {
        ConfigException error = Assertions.assertThrows(ConfigException.class,
                () -> binder(Map.of()).bind(translationSpec(true)));

        Assertions.assertTrue(error.getMessage().contains("libretranslate.url"));
    }

    @Test
    void missingOptionalKeyHasNoValue() {
        ConfigSpec spec = new ConfigSpec("discord", List.of(
                new ConfigKey("token", "discord.token")));

        ModuleConfig config = binder(Map.of()).bind(spec);

        Assertions.assertFalse(config.has("token"));
        Assertions.assertNull(config.text("token"));
    }

    @Test
    void moduleCannotReadUndeclaredKey() {
        ModuleConfig config = binder(Map.of(
                "libretranslate.url", "http://global:5000")).bind(translationSpec(true));

        Assertions.assertThrows(ConfigException.class, () -> config.text("token"));
    }

    @Test
    void environmentSourceConvertsKeyToVariableName() {
        EnvironmentConfigSource source = new EnvironmentConfigSource(Map.of(
                "SPEECH_GROQ_API_KEY", "secret"));

        Assertions.assertEquals("secret", source.find("speech.groq-api-key").orElseThrow());
    }

    @Test
    void environmentSourceOverridesPropertiesFile() {
        ConfigSource environment = new EnvironmentConfigSource(Map.of(
                "BOT_TOKEN", "env-token"));
        ConfigSource properties = new MapConfigSource(Map.of(
                "bot.token", "file-token"));
        ConfigSource composite = new CompositeConfigSource(
                List.of(environment, properties));

        Assertions.assertEquals("env-token", composite.find("bot.token").orElseThrow());
    }

    @Test
    void botConfigFailsWithoutBotToken() {
        ConfigException error = Assertions.assertThrows(ConfigException.class,
                () -> new BotConfig(new MapConfigSource(Map.of())));

        Assertions.assertTrue(error.getMessage().contains("bot.token"));
    }
}
