package org.translatorBot.Handler;

import org.translatorBot.Stats.StatisticsService;
import org.translatorBot.Stats.TranslationStatistics;
import org.translatorBot.Ui;

import java.util.Optional;

/**
 * Показывает глобальную статистику использования бота.
 */
public class StatsHandler {
    private final StatisticsService statistics;
    private final Ui ui;

    /**
     * @param statistics статистика
     * @param ui         тексты интерфейса
     */
    public StatsHandler(StatisticsService statistics, Ui ui) {
        this.statistics = statistics;
        this.ui = ui;
    }

    /**
     * Создаёт ответ с общей статистикой.
     *
     * @param chatId идентификатор чата
     * @return ответ со статистикой
     */
    public Reply show(long chatId) {
        Optional<TranslationStatistics> stats = statistics.global();
        if (stats.isEmpty()) {
            return new Reply(chatId, ui.statsUnavailable);
        }
        if (stats.get().isEmpty()) {
            return new Reply(chatId, ui.statsEmpty, ui.menuOnly());
        }
        return new Reply(chatId, ui.statistics(stats.get()), ui.menuOnly());
    }
}
