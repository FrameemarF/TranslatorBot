package org.translatorBot;

/**
 * Точка входа приложения-переводчика.
 */
public class Main {

    /**
     * Запускает {@link BotApplication}.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        String port = System.getenv("PORT");
        if (port != null && !port.isBlank()) {
            new HealthServer(Integer.parseInt(port.trim())).start();
        }
        if (!new BotApplication().run()) {
            System.exit(1);
        }
    }
}
