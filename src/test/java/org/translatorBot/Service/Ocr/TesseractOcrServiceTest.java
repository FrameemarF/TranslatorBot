package org.translatorBot.Service.Ocr;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.translatorBot.Language;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Тесты {@link TesseractOcrService} на встроенном {@link HttpServer}:
 * формирование multipart-запроса, разбор ответа и обработка ошибок.
 */
class TesseractOcrServiceTest {
    /** Встроенный HTTP-сервер вместо настоящего OCR. */
    private HttpServer server;
    /** HTTP-статус ответа. */
    private volatile int status = 200;
    /** Тело ответа сервиса. */
    private volatile String responseBody;
    /** Тело полученного запроса. */
    private volatile String receivedBody;
    /** Путь полученного запроса. */
    private volatile String requestedPath;
    /** Заголовок Upgrade (не должен отправляться). */
    private volatile String upgradeHeader;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            requestedPath = ex.getRequestURI().getPath();
            upgradeHeader = ex.getRequestHeaders().getFirst("Upgrade");
            receivedBody = new String(ex.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);

            byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(status, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private TesseractOcrService service() {
        return new TesseractOcrService(
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void returnsRecognizedTextAndSendsMultipartRequest() {
        responseBody = "{\"data\":{\"exit\":{\"code\":0},"
                + "\"stdout\":\"Hello world\\n\"}}";

        String result = service().recognize(new byte[]{1, 2, 3}, "photo.jpg", Language.EN);

        Assertions.assertEquals("Hello world", result);
        Assertions.assertEquals("/tesseract", requestedPath);
        Assertions.assertNull(upgradeHeader);
        Assertions.assertTrue(receivedBody.contains("\"languages\":[\"eng\"]"));
        Assertions.assertTrue(receivedBody.contains("filename=\"photo.jpg\""));
    }

    @Test
    void throwsWhenTextIsEmpty() {
        responseBody = "{\"data\":{\"exit\":{\"code\":0},\"stdout\":\"   \"}}";

        Assertions.assertThrows(OcrUnrecognizedException.class,
                () -> service().recognize(new byte[]{1}, "photo.png", Language.RU));
    }

    @Test
    void throwsWhenServiceReturnsError() {
        status = 500;
        responseBody = "{\"error\":\"internal\"}";

        Assertions.assertThrows(OcrUnavailableException.class,
                () -> service().recognize(new byte[]{1}, "photo.png", Language.RU));
    }

    @Test
    void throwsWhenTesseractExitsWithError() {
        responseBody = "{\"data\":{\"exit\":{\"code\":1},"
                + "\"stderr\":\"bad image\",\"stdout\":\"\"}}";

        Assertions.assertThrows(OcrUnavailableException.class,
                () -> service().recognize(new byte[]{1}, "photo.png", Language.RU));
    }
}
