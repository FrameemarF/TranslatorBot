package org.translatorBot.Model;

import java.util.List;
import java.util.Locale;

/**
 * Проверяет, что файл имеет поддерживаемое графическое расширение.
 */
public class ImageFormat {

    /** Поддерживаемые расширения изображений. */
    private final List<String> extensions =
            List.of("jpg", "jpeg", "png", "webp", "bmp", "gif");

    /**
     * Проверяет имя файла.
     *
     * @param fileName имя файла или {@code null}
     * @return {@code true}, если расширение поддерживается
     */
    public boolean supports(String fileName) {
        if (fileName == null) {
            return false;
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return false;
        }
        String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return extensions.contains(extension);
    }
}
