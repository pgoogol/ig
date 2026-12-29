package com.pgoogol.reels.telegram;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param chatId jedyny czat, z którym bot rozmawia
 */
@ConfigurationProperties(prefix = "reels.telegram")
public record TelegramProperties(
    @DefaultValue("") String botToken,
    @Nullable Long chatId,
    @DefaultValue("https://api.telegram.org") String apiUrl) {

    public boolean isComplete() {

        return !botToken.isBlank() && Objects.nonNull(chatId);
    }

    /** Token nie może trafić do logów razem z konfiguracją. */
    @Override
    public String toString() {

        return "TelegramProperties[isComplete=%s]".formatted(isComplete());
    }
}
