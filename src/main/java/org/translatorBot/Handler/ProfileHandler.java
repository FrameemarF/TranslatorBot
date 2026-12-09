package org.translatorBot.Handler;

import org.translatorBot.History.Platform;
import org.translatorBot.Stats.StatisticsService;
import org.translatorBot.Stats.TranslationStatistics;
import org.translatorBot.Ui;
import org.translatorBot.User.UserProfile;
import org.translatorBot.User.UserRepository;

import java.util.Optional;

/**
 * Показывает профиль пользователя и его личную статистику.
 */
public class ProfileHandler {
    private final UserRepository users;
    private final StatisticsService statistics;
    private final Ui ui;
    private final Platform platform;

    /**
     * @param users      профили пользователей
     * @param statistics статистика
     * @param ui         тексты интерфейса
     * @param platform   платформа пользователя
     */
    public ProfileHandler(UserRepository users, StatisticsService statistics,
                          Ui ui, Platform platform) {
        this.users = users;
        this.statistics = statistics;
        this.ui = ui;
        this.platform = platform;
    }

    /**
     * Создаёт ответ с профилем и личной статистикой.
     *
     * @param chatId    идентификатор чата
     * @param accountId идентификатор аккаунта
     * @return ответ с профилем
     */
    public Reply show(long chatId, long accountId) {
        Optional<UserProfile> profile = users.profile(platform, accountId);
        Optional<TranslationStatistics> stats = statistics.personal(platform, accountId);
        if (profile.isEmpty() || stats.isEmpty()) {
            return new Reply(chatId, ui.profileUnavailable);
        }
        return new Reply(chatId, ui.profile(profile.get(), platform, stats.get()), ui.menuOnly());
    }
}
