package org.translatorBot.Platforms;

import java.nio.file.Path;

/**
 * Загрузка входящих файлов из мессенджера.
 */
public interface FileDownloader {

    /**
     * Скачивает файл по идентификатору во временный файл.
     * Вызывающий код отвечает за удаление полученного файла.
     *
     * @param fileId идентификатор файла
     * @return путь к скачанному временному файлу
     * @throws FileDownloadException при ошибке скачивания
     */
    Path download(String fileId);
}
