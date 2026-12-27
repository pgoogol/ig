package com.pgoogol.reels.telegram;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.PropertyNamingStrategies.SnakeCaseStrategy;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * Wiadomość do bota. Czytamy tylko te pola, których używamy, więc nowy rodzaj treści w
 * Telegramie nie zatrzyma odbierania.
 */
@JsonNaming(SnakeCaseStrategy.class)
public record TelegramUpdate(long updateId, @Nullable Message message) {

    /** @param text pusty, gdy ktoś wysłał np. zdjęcie */
    public record Message(Chat chat, @Nullable String text) {
    }

    public record Chat(long id) {
    }
}
