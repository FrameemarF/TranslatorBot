package org.translatorBot.Config;

import java.util.List;

/**
 * Корневая конфигурация приложения.
 * <p>
 * Собирается из двух источников: переменных окружения (приоритет выше)
 * и файла {@code application.properties}. Каждый компонент получает только
 * свою часть настроек через {@link ConfigBinder}: например, Discord-боту
 * не передаются данные для подключения к базе данных.
 */
public class BotConfig {
    /** Настройки Telegram. */
    private final TelegramConfig telegram;
    /** Настройки Discord. */
    private final DiscordConfig discord;
    /** Настройки базы данных. */
    private final DatabaseConfig database;
    /** Настройки перевода. */
    private final TranslationConfig translation;
    /** Настройки распознавания речи. */
    private final SpeechConfig speech;
    /** Настройки озвучки. */
    private final TtsConfig tts;
    /** Настройки распознавания текста на изображениях. */
    private final OcrConfig ocr;

    /**
     * Загружает конфигурацию из окружения и {@code application.properties}.
     *
     * @throws ConfigException если не задан обязательный ключ
     */
    public BotConfig() {
        this(new CompositeConfigSource(List.of(
                new EnvironmentConfigSource(),
                new MapConfigSource(new ConfigLoader().load()))));
    }

    /**
     * Собирает конфигурацию из заданного источника. Используется в тестах
     * и позволяет подменить способ чтения настроек.
     *
     * @param source источник значений конфигурации
     * @throws ConfigException если не задан обязательный ключ
     */
    public BotConfig(ConfigSource source) {
        ConfigBinder binder = new ConfigBinder(source);

        ModuleConfig telegramModule = binder.bind(new ConfigSpec("telegram", List.of(
                new ConfigKey("token", "bot.token", true, null))));
        ModuleConfig discordModule = binder.bind(new ConfigSpec("discord", List.of(
                new ConfigKey("token", "discord.token"))));
        ModuleConfig databaseModule = binder.bind(new ConfigSpec("database", List.of(
                new ConfigKey("url", "database.url",
                        "jdbc:postgresql://localhost:5432/translatorbot"),
                new ConfigKey("user", "database.user", "translatorbot"),
                new ConfigKey("password", "database.password", "translatorbot"))));
        ModuleConfig translationModule = binder.bind(new ConfigSpec("translation", List.of(
                new ConfigKey("url", "libretranslate.url", "http://localhost:5000"))));
        ModuleConfig speechModule = binder.bind(new ConfigSpec("speech", List.of(
                new ConfigKey("provider", "speech.provider", "groq"),
                new ConfigKey("groq-api-key", "groq.api-key"),
                new ConfigKey("groq-model", "groq.model", "whisper-large-v3-turbo"),
                new ConfigKey("whisper-url", "whisper.url", "http://localhost:9000"))));
        ModuleConfig ttsModule = binder.bind(new ConfigSpec("tts", List.of(
                new ConfigKey("url", "tts.url", "http://localhost:5050"))));
        ModuleConfig ocrModule = binder.bind(new ConfigSpec("ocr", List.of(
                new ConfigKey("url", "ocr.url", "http://localhost:5052"))));

        this.telegram = new TelegramConfig(telegramModule.text("token"));
        this.discord = new DiscordConfig(discordModule.text("token"));
        this.database = new DatabaseConfig(databaseModule.text("url"),
                databaseModule.text("user"), databaseModule.text("password"));
        this.translation = new TranslationConfig(translationModule.text("url"));
        this.speech = new SpeechConfig(speechModule.text("provider"),
                speechModule.text("groq-api-key"), speechModule.text("groq-model"),
                speechModule.text("whisper-url"));
        this.tts = new TtsConfig(ttsModule.text("url"));
        this.ocr = new OcrConfig(ocrModule.text("url"));
    }

    /** @return настройки Telegram */
    public TelegramConfig telegram() {
        return telegram;
    }

    /** @return настройки Discord */
    public DiscordConfig discord() {
        return discord;
    }

    /** @return настройки базы данных */
    public DatabaseConfig database() {
        return database;
    }

    /** @return настройки перевода */
    public TranslationConfig translation() {
        return translation;
    }

    /** @return настройки распознавания речи */
    public SpeechConfig speech() {
        return speech;
    }

    /** @return настройки озвучки */
    public TtsConfig tts() {
        return tts;
    }

    /** @return настройки распознавания текста на изображениях */
    public OcrConfig ocr() {
        return ocr;
    }
}
