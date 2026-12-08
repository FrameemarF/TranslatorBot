package org.translatorBot.Handler;

import org.translatorBot.Language;
import org.translatorBot.Session.Session;
import org.translatorBot.Ui;

/**
 * Шаги диалога бота: показ меню и справки, выбор языков, запрос текста
 * и возврат на предыдущий шаг.
 * <p>
 * Каждый шаг меняет состояние {@link Session} и возвращает готовый {@link Reply}.
 * Отправкой ответа занимается {@link Router}.
 */
public class DialogFlow {
    private final Ui ui;

    /**
     * Создаёт сценарий диалога с заданными зависимостями.
     *
     * @param ui источник текстов и клавиатур
     */
    public DialogFlow(Ui ui) {
        this.ui = ui;
    }

    /**
     * Сбрасывает сессию и показывает приветствие с главным меню.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @return ответ с главным меню
     */
    public Reply showMenu(long chatId, Session s) {
        s.reset();
        return new Reply(chatId, ui.start, ui.mainMenu());
    }

    /**
     * Показывает справку.
     *
     * @param chatId идентификатор чата
     * @return ответ со справкой
     */
    public Reply showHelp(long chatId) {
        return new Reply(chatId, ui.help);
    }

    /**
     * Сообщает, что команда или кнопка не распознаны.
     *
     * @param chatId идентификатор чата
     * @return ответ с предупреждением
     */
    public Reply showUnknown(long chatId) {
        return new Reply(chatId, ui.unknownCmd);
    }

    /**
     * Сообщает о неизвестной команде и показывает справку.
     *
     * @param chatId идентификатор чата
     * @return ответ с предупреждением и справкой
     */
    public Reply showUnknownAndHelp(long chatId) {
        return new Reply(chatId, ui.unknownCmd + "\n\n" + ui.help);
    }

    /**
     * Подсказывает, как начать работу, если сообщение пришло вне сценария перевода.
     *
     * @param chatId идентификатор чата
     * @return ответ с подсказкой
     */
    public Reply showUseStart(long chatId) {
        return new Reply(chatId, ui.useStart, ui.mainMenu());
    }

    /**
     * Сообщает, что присланный тип материала не поддерживается.
     *
     * @param chatId идентификатор чата
     * @return ответ с предупреждением
     */
    public Reply showUnsupportedMaterial(long chatId) {
        return new Reply(chatId, ui.unsupportedMaterial);
    }

    /**
     * Начинает перевод как обычно: пользователь выбирает оба языка.
     * Используется кнопкой «Сменить язык», чтобы настройка языка-цели
     * по умолчанию не менялась.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @return ответ с выбором языка-источника
     */
    public Reply startSourceChoice(long chatId, Session s) {
        s.reset();
        s.setState(Session.State.CHOOSING_SOURCE);
        return new Reply(chatId, ui.chooseSourceLang, ui.sourceChoice());
    }

    /**
     * Начинает перевод с языком-целью из настроек: если он задан, пользователь
     * выбирает только язык-источник.
     *
     * @param chatId        идентификатор чата
     * @param s             сессия пользователя
     * @param defaultTarget язык-цель по умолчанию или {@code null}
     * @return ответ с выбором языка-источника
     */
    public Reply startTranslation(long chatId, Session s, Language defaultTarget) {
        s.reset();
        s.setTarget(defaultTarget);
        s.setState(Session.State.CHOOSING_SOURCE);
        return new Reply(chatId, ui.chooseSourceLang, ui.sourceChoice());
    }

    /**
     * Сохраняет выбранный язык-источник. Если язык-цель уже задан настройками,
     * шаг выбора цели пропускается.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @param source выбранный язык-источник
     * @return следующий шаг диалога
     */
    public Reply pickSource(long chatId, Session s, Language source) {
        s.setSource(source);
        if (s.getTarget() == null) {
            s.setState(Session.State.CHOOSING_TARGET);
            return new Reply(chatId, ui.chooseTargetLang, ui.targetChoice());
        }
        if (s.getTarget() == source) {
            s.setTarget(null);
            s.setState(Session.State.CHOOSING_TARGET);
            return new Reply(chatId, ui.sameLanguages, ui.targetChoice());
        }
        return askForText(chatId, s);
    }

    /**
     * Сохраняет выбранный язык-цель. Если он совпадает с языком-источником,
     * просит выбрать другой. Иначе переводит сессию к ожиданию текста.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @param target выбранный язык-цель
     * @return следующий шаг диалога
     */
    public Reply pickTarget(long chatId, Session s, Language target) {
        if (target == s.getSource()) {
            return new Reply(chatId, ui.sameLanguages, ui.targetChoice());
        }
        s.setTarget(target);
        return askForText(chatId, s);
    }

    /**
     * Переводит сессию в состояние ожидания текста и просит пользователя
     * отправить материал для перевода.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @return ответ с запросом материала
     */
    public Reply askForText(long chatId, Session s) {
        s.setState(Session.State.WAITING_TEXT);
        return new Reply(chatId, ui.askText);
    }

    /**
     * Возвращает пользователя на предыдущий шаг сценария в зависимости от
     * текущего состояния сессии. Если шаг назад невозможен — сбрасывает
     * сессию и показывает главное меню.
     *
     * @param chatId идентификатор чата
     * @param s      сессия пользователя
     * @return ответ предыдущего шага
     */
    public Reply goBack(long chatId, Session s) {
        return switch (s.getState()) {
            case WAITING_TEXT -> {
                s.setState(Session.State.CHOOSING_TARGET);
                yield new Reply(chatId, ui.chooseTargetLang, ui.targetChoice());
            }
            case CHOOSING_TARGET -> startSourceChoice(chatId, s);
            default -> {
                s.reset();
                yield new Reply(chatId, ui.backToMenu, ui.mainMenu());
            }
        };
    }
}
