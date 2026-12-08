package org.translatorBot.Handler;

import org.translatorBot.History.Platform;
import org.translatorBot.Language;
import org.translatorBot.Service.Speech.SpeechSynthesisService;
import org.translatorBot.User.ResponseMode;
import org.translatorBot.User.UserProfile;
import org.translatorBot.User.UserRepository;

import java.util.List;

/**
 * Готовит голосовую часть ответа в соответствии с настройками пользователя.
 * <p>
 * Отправкой аудио занимается {@link Router}.
 */
public class VoiceReplyPreparer {
    private final SpeechSynthesisService tts;
    private final UserRepository users;
    private final Platform platform;

    /**
     * @param tts      сервис синтеза речи
     * @param users    профили пользователей
     * @param platform платформа пользователя
     */
    public VoiceReplyPreparer(SpeechSynthesisService tts, UserRepository users,
                              Platform platform) {
        this.tts = tts;
        this.users = users;
        this.platform = platform;
    }

    /**
     * Готовит аудио, если у пользователя включён режим «текст + голос».
     *
     * @param accountId идентификатор аккаунта
     * @param text      переведённый текст
     * @param target    язык перевода
     * @return {@code null}, если озвучка выключена; пустой список при ошибке
     */
    public List<byte[]> prepare(long accountId, String text, Language target) {
        UserProfile profile = users.profile(platform, accountId).orElse(null);
        if (profile == null || profile.responseMode() != ResponseMode.TEXT_AND_VOICE) {
            return null;
        }
        return tts.synthesize(text, target);
    }
}
