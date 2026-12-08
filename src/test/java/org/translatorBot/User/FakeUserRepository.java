package org.translatorBot.User;

import org.translatorBot.History.Platform;
import org.translatorBot.Language;

import java.time.Instant;
import java.util.Optional;

/**
 * Тестовая заглушка {@link UserRepository}: хранит профиль в памяти
 * и позволяет имитировать недоступность базы данных.
 */
public class FakeUserRepository implements UserRepository {
    /** Профиль, который возвращает {@link #profile}. */
    public UserProfile profile;
    /** Количество вызовов {@link #createOrUpdate}. */
    public int createOrUpdateCalls;
    /** Последний сохранённый язык-цель. */
    public Language savedTarget;
    /** Последний сохранённый режим ответа. */
    public ResponseMode savedMode;
    /** Если {@code true}, операции завершаются ошибкой. */
    public boolean fail;

    /** {@inheritDoc} */
    @Override
    public void createOrUpdate(Platform platform, long accountId, String userName, Instant now) {
        createOrUpdateCalls++;
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserProfile> profile(Platform platform, long accountId) {
        return fail ? Optional.empty() : Optional.ofNullable(profile);
    }

    /** {@inheritDoc} */
    @Override
    public boolean saveTarget(Platform platform, long accountId, Language target) {
        savedTarget = target;
        return !fail;
    }

    /** {@inheritDoc} */
    @Override
    public boolean saveMode(Platform platform, long accountId, ResponseMode mode) {
        savedMode = mode;
        return !fail;
    }
}
