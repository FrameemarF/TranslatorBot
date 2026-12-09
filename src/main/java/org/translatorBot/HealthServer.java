package org.translatorBot;

import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Минимальный HTTP-сервер для хостингов, которым нужен открытый порт
 * (например, Render Web Service). Сам бот работает через long polling,
 * поэтому порт ему не нужен, но без него Render считает деплой неуспешным.
 */
public class HealthServer {
    /** Логгер сервера. */
    private final Logger log = LoggerFactory.getLogger(getClass());

    /** Порт, который нужно открыть. */
    private final int port;

    /**
     * @param port порт из переменной окружения {@code PORT}
     */
    public HealthServer(int port) {
        this.port = port;
    }

    /**
     * Запускает сервер. На любой запрос отвечает {@code 200 OK}.
     *
     * @throws IllegalStateException если порт занят или недоступен
     */
    public void start() {
        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress("0.0.0.0", port), 0);
            server.createContext("/", exchange -> {
                byte[] body = "OK".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            log.info("Health server started on port {}", port);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to start health server on port " + port, e);
        }
    }
}
