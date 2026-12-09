package org.translatorBot.Handler;

import org.translatorBot.History.Platform;
import org.translatorBot.Language;
import org.translatorBot.Ui;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;
import org.translatorBot.User.UserRepository;

import java.util.Optional;

/**
 * Экран настроек: язык-цель и режим ответа по умолчанию.
 */
public class SettingsHandler {
    private final UserRepository users;
    private final Ui ui;
    private final Platform platform;

    /**
     * @param users    профили пользователей
     * @param ui       тексты интерфейса
     * @param platform платформа пользователя
     */
    public SettingsHandler(UserRepository users, Ui ui, Platform platform) {
        this.users = users;
        this.ui = ui;
        this.platform = platform;
    }

    /**
     * Открывает настройки.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @return ответ с настройками
     */
    public Reply show(long chatId, long accountId) {
        Optional<UserProfile> profile = users.profile(platform, accountId);
        if (profile.isEmpty()) {
            return new Reply(chatId, ui.settingsUnavailable);
        }
        return new Reply(chatId, ui.settings(profile.get()),
                ui.settingsMenu(profile.get().target(), profile.get().responseMode()));
    }

    /**
     * Сохраняет язык-цель и показывает обновлённые настройки.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @param target    язык или {@code null}, чтобы сбросить настройку
     * @return ответ с обновлёнными настройками
     */
    public Reply selectTarget(long chatId, long accountId, Language target) {
        if (users.saveTarget(platform, accountId, target)) {
            return show(chatId, accountId);
        }
        return new Reply(chatId, ui.settingsUnavailable);
    }

    /**
     * Сохраняет режим ответа и подтверждает изменение.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @param mode      новый режим
     * @return ответ с подтверждением
     */
    public Reply selectMode(long chatId, long accountId, ResponseMode mode) {
        if (!users.saveMode(platform, accountId, mode)) {
            return new Reply(chatId, ui.settingsUnavailable);
        }
        Optional<UserProfile> profile = users.profile(platform, accountId);
        if (profile.isEmpty()) {
            return new Reply(chatId, ui.settingsUnavailable);
        }
        return new Reply(chatId, ui.settingsSaved(profile.get()), ui.menuOnly());
    }
}
