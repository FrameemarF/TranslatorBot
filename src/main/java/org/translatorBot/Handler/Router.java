package org.translatorBot.Handler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.translatorBot.History.Platform;
import org.translatorBot.Model.MessageType;
import org.translatorBot.Model.UserCallback;
import org.translatorBot.Model.UserMessage;
import org.translatorBot.Platforms.MessageSender;
import org.translatorBot.Session.Session;
import org.translatorBot.Session.SessionStore;
import org.translatorBot.User.UserRepository;

import java.time.Instant;

/**
 * Маршрутизатор входящих обновлений.
 * <p>
 * Принимает универсальные модели, распределяет их по обработчикам и отправляет
 * полученный {@link Reply} через {@link MessageSender}. Один экземпляр создаётся
 * для конкретной платформы.
 */
public class Router {
    /** Логгер маршрутизатора. */
    private final Logger log = LoggerFactory.getLogger(getClass());

    /** Отправитель сообщений платформы. */
    private final MessageSender sender;
    /** Хранилище сессий пользователей. */
    private final SessionStore sessions;
    /** Обработчик команд. */
    private final CommandHandler commands;
    /** Обработчик нажатий кнопок. */
    private final CallbackHandler callbacks;
    /** Шаги диалога. */
    private final DialogFlow flow;
    /** Обработчик текста. */
    private final TextHandler text;
    /** Обработчик файлов. */
    private final DocumentHandler documents;
    /** Обработчик голосовых. */
    private final VoiceHandler voice;
    /** Обработчик изображений. */
    private final PhotoHandler photos;
    /** Платформа пользователя. */
    private final Platform platform;
    /** Профили пользователей (регистрация при первом обращении). */
    private final UserRepository users;

    /**
     * @param sender    отправитель сообщений платформы
     * @param sessions  хранилище сессий
     * @param commands  обработчик команд
     * @param callbacks обработчик нажатий кнопок
     * @param flow      шаги диалога
     * @param text      обработчик текста
     * @param documents обработчик файлов
     * @param voice     обработчик голосовых
     * @param photos    обработчик изображений
     * @param platform  платформа пользователя
     * @param users     профили пользователей
     */
    public Router(MessageSender sender, SessionStore sessions, CommandHandler commands,
                  CallbackHandler callbacks, DialogFlow flow, TextHandler text,
                  DocumentHandler documents, VoiceHandler voice, PhotoHandler photos,
                  Platform platform, UserRepository users) {
        this.sender = sender;
        this.sessions = sessions;
        this.commands = commands;
        this.callbacks = callbacks;
        this.flow = flow;
        this.text = text;
        this.documents = documents;
        this.voice = voice;
        this.photos = photos;
        this.platform = platform;
        this.users = users;
    }

    /**
     * Обрабатывает нажатие inline-кнопки.
     *
     * @param callback универсальный callback
     */
    public void handleCallback(UserCallback callback) {
        sender.ackCallback(callback.callbackId());
        dispatch(callbacks.handle(callback));
    }

    /**
     * Обрабатывает входящее сообщение: регистрирует пользователя, а затем
     * распределяет сообщение по командам и типам материала.
     *
     * @param msg универсальное сообщение
     */
    public void handleMessage(UserMessage msg) {
        users.createOrUpdate(platform, msg.accountId(), msg.userName(), Instant.now());
        Session session = sessions.get(msg.accountId());

        if (msg.type() == MessageType.TEXT && msg.text().trim().startsWith("/")) {
            dispatch(commands.handle(msg.chatId(), msg.accountId(), msg.text(), session));
        } else if (session.getState() == Session.State.WAITING_TEXT) {
            dispatch(handleMaterial(msg, session));
        } else {
            dispatch(flow.showUseStart(msg.chatId()));
        }
    }

    /**
     * Передаёт материал подходящему обработчику. Если языки не выбраны
     * (устаревшая кнопка) — начинает выбор заново.
     *
     * @param msg сообщение с материалом
     * @param s   сессия пользователя
     * @return ответ обработчика
     */
    private Reply handleMaterial(UserMessage msg, Session s) {
        if (s.getSource() == null || s.getTarget() == null) {
            return flow.startSourceChoice(msg.chatId(), s);
        }
        return switch (msg.type()) {
            case TEXT -> text.handle(msg, s);
            case DOCUMENT -> documents.handle(msg, s);
            case VOICE -> voice.handle(msg, s);
            case PHOTO -> photos.handle(msg, s);
            default -> {
                log.debug("No material handler for {}", msg.type());
                yield flow.showUnsupportedMaterial(msg.chatId());
            }
        };
    }

    /**
     * Отправляет ответ через платформу.
     *
     * @param reply готовый ответ
     */
    private void dispatch(Reply reply) {
        if (reply == null) {
            return;
        }
        if (reply.hasDocument()) {
            sender.sendDocument(reply.chatId(), reply.documentName(), reply.documentContent(),
                    reply.text(), reply.keyboard());
        } else {
            sender.send(reply.chatId(), reply.text(), reply.keyboard());
        }
        for (byte[] part : reply.voices()) {
            sender.sendVoice(reply.chatId(), part, "voice.ogg");
        }
    }
}
