package org.translatorBot.Service.Ocr;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.Language;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * Распознавание текста через {@code hertzg/tesseract-server} (эндпоинт
 * {@code POST /tesseract}).
 * <p>
 * Запрос отправляется как {@code multipart/form-data} с полями {@code options}
 * (JSON с языками) и {@code file}. Ответ содержит распознанный текст в поле
 * {@code data.stdout}.
 */
public class TesseractOcrService implements OcrService {

    /** Таймаут установки соединения. */
    private final Duration connectTimeout = Duration.ofSeconds(5);
    /** Таймаут запроса: OCR на CPU может занять время. */
    private final Duration requestTimeout = Duration.ofSeconds(60);
    /**
     * HTTP-клиент, переиспользуется между запросами.
     * <p>
     * Принудительно используется HTTP/1.1: Tesseract-сервер не поддерживает
     * h2c-апгрейд и закрывает соединение без ответа.
     */
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(connectTimeout)
            .version(HttpClient.Version.HTTP_1_1)
            .build();
    /** Маппер для разбора JSON-ответа. */
    private final ObjectMapper json = new ObjectMapper();
    /** Логгер сервиса. */
    private final Logger log = LoggerFactory.getLogger(getClass());
    /** Полный адрес эндпоинта распознавания. */
    private final URI endpoint;

    /**
     * @param baseUrl базовый адрес OCR-сервиса, например
     *                {@code http://localhost:8884}; завершающий слэш необязателен
     */
    public TesseractOcrService(String baseUrl) {
        String base = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        this.endpoint = URI.create(base + "/tesseract");
    }

    /**
     * Распознаёт текст на изображении.
     *
     * @param image    байты изображения
     * @param fileName имя файла для multipart-запроса
     * @param language язык текста
     * @return распознанный непустой текст
     * @throws OcrUnrecognizedException если текст не найден
     * @throws OcrUnavailableException  если сервис недоступен или вернул ошибку
     */
    @Override
    public String recognize(byte[] image, String fileName, Language language) {
        if (image == null || image.length == 0) {
            throw new OcrUnrecognizedException();
        }

        String boundary = "----TranslatorBot" + UUID.randomUUID();
        HttpRequest request = HttpRequest.newBuilder(endpoint)
                .timeout(requestTimeout)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(
                        multipart(boundary, image, fileName, language)))
                .build();

        try {
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new OcrUnavailableException("Tesseract HTTP "
                        + response.statusCode() + ": " + response.body());
            }
            String text = extractText(response.body());
            log.debug("OCR [{}], {} chars", language.ocrCode, text.length());
            return text;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OcrUnavailableException("OCR request interrupted", e);
        } catch (IOException e) {
            throw new OcrUnavailableException("OCR request failed: " + e.getMessage(), e);
        }
    }

    /**
     * Формирует тело multipart/form-data с полями {@code options} и {@code file}.
     *
     * @param boundary разделитель частей формы
     * @param image    содержимое изображения
     * @param fileName имя файла
     * @param language язык текста
     * @return готовое тело запроса
     */
    private byte[] multipart(String boundary, byte[] image, String fileName,
                             Language language) {
        String options = "{\"languages\":[\"" + language.ocrCode + "\"]}";
        String safeName = safeFileName(fileName);

        ByteArrayOutputStream out = new ByteArrayOutputStream(image.length + 512);
        write(out, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"options\"\r\n"
                + "Content-Type: application/json\r\n\r\n"
                + options + "\r\n");
        write(out, "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\""
                + safeName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n");
        out.writeBytes(image);
        write(out, "\r\n--" + boundary + "--\r\n");
        return out.toByteArray();
    }

    /**
     * Записывает строку в буфер в UTF-8.
     *
     * @param out  буфер запроса
     * @param text текст
     */
    private void write(ByteArrayOutputStream out, String text) {
        out.writeBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Оставляет в имени файла только безопасные символы.
     *
     * @param fileName исходное имя или {@code null}
     * @return безопасное имя
     */
    private String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "image";
        }
        return fileName.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /**
     * Извлекает текст из JSON-ответа сервиса.
     *
     * @param body тело ответа
     * @return распознанный непустой текст
     * @throws OcrUnrecognizedException если текст пуст
     * @throws OcrUnavailableException  если ответ некорректен или Tesseract завершился с ошибкой
     */
    private String extractText(String body) {
        try {
            JsonNode root = json.readTree(body);
            JsonNode data = root.has("data") ? root.path("data") : root;

            int exitCode = data.path("exit").path("code").asInt(0);
            if (exitCode != 0) {
                throw new OcrUnavailableException("Tesseract exit code " + exitCode
                        + ": " + data.path("stderr").asText(""));
            }

            String text = data.path("stdout").asText("").strip();
            if (text.isBlank()) {
                throw new OcrUnrecognizedException();
            }
            return text;
        } catch (JsonProcessingException e) {
            throw new OcrUnavailableException("Invalid OCR response", e);
        }
    }
}
