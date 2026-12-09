package org.translatorBot.Database;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.Config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;

/**
 * Точка доступа к базе данных с простым пулом соединений.
 * <p>
 * Миграции применяются один раз при старте приложения. Дальше сервисы
 * берут готовые соединения из пула и возвращают их через {@link #release}.
 */
public class JdbcDatabase implements AutoCloseable {
    /** Логгер. */
    private final Logger log = LoggerFactory.getLogger(getClass());

    /** Настройки подключения. */
    private final DatabaseConfig config;
    /** Свободные соединения пула. */
    private final BlockingQueue<Connection> available = new LinkedBlockingQueue<>();
    /** Максимальное количество соединений. */
    private final int maxConnections = 8;
    /** Ограничитель количества выданных соединений. */
    private final Semaphore permits = new Semaphore(maxConnections);
    /** Замок однократной миграции. */
    private final Object migrationLock = new Object();

    /** Признак того, что миграции уже применены. */
    private volatile boolean migrated;

    /**
     * @param config настройки подключения
     */
    public JdbcDatabase(DatabaseConfig config) {
        this.config = config;
    }

    /**
     * Берёт соединение из пула или открывает новое, если пул пуст.
     *
     * @return соединение с базой
     * @throws SQLException если подключиться не удалось
     */
    public Connection open() throws SQLException {
        try {
            permits.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrupted while waiting for a database connection", e);
        }

        Connection connection = available.poll();
        if (connection != null) {
            try {
                if (!connection.isClosed()) {
                    return connection;
                }
            } catch (SQLException e) {
                log.warn("Failed to check pooled connection, opening a new one", e);
            }
        }

        try {
            return DriverManager.getConnection(config.url(), config.user(), config.password());
        } catch (SQLException e) {
            permits.release();
            throw e;
        }
    }

    /**
     * Возвращает соединение в пул.
     *
     * @param connection соединение или {@code null}
     */
    public void release(Connection connection) {
        if (connection == null) {
            return;
        }
        boolean returned = false;
        try {
            if (!connection.isClosed()) {
                returned = available.offer(connection);
            }
        } catch (SQLException e) {
            log.warn("Failed to return connection to the pool", e);
        }
        if (!returned) {
            try {
                connection.close();
            } catch (SQLException e) {
                log.warn("Failed to close database connection", e);
            }
        }
        permits.release();
    }

    /**
     * Применяет миграции. Вызывается один раз при старте приложения.
     *
     * @throws SQLException если база недоступна или миграция не выполнена
     */
    public void migrate() throws SQLException {
        synchronized (migrationLock) {
            if (migrated) {
                return;
            }
            Connection connection = open();
            try {
                new DatabaseMigrator().migrate(connection);
                migrated = true;
                log.info("Database migrations applied");
            } finally {
                release(connection);
            }
        }
    }

    /** Закрывает все свободные соединения пула. */
    @Override
    public void close() {
        Connection connection;
        while ((connection = available.poll()) != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                log.warn("Failed to close database connection", e);
            }
        }
    }
}
