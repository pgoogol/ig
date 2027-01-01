package com.pgoogol.reels.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Tokeny dla REST. Pusty zamyka swoją drogę, a za krótki zatrzymuje start.
 *
 * @param apiToken       pełny dostęp, dla konsoli
 * @param extensionToken samo dodawanie rolek, dla rozszerzenia Chrome
 */
@ConfigurationProperties(prefix = "reels.security")
public record ApiSecurityProperties(@DefaultValue("") String apiToken,
                                    @DefaultValue("") String extensionToken) {

    static final int MIN_TOKEN_LENGTH = 32;

    public ApiSecurityProperties {

        requireLongEnough("REELS_API_TOKEN", apiToken);
        requireLongEnough("REELS_EXTENSION_TOKEN", extensionToken);
    }

    private static void requireLongEnough(String variable, String token) {

        boolean tooShort = !token.isBlank() && token.length() < MIN_TOKEN_LENGTH;
        if (tooShort) {

            throw new IllegalArgumentException(
                "%s musi mieć co najmniej %d znaków".formatted(variable, MIN_TOKEN_LENGTH));
        }
    }

    /** Tokeny nie mogą trafić do logów razem z konfiguracją. */
    @Override
    public String toString() {

        return "ApiSecurityProperties[ukryte]";
    }
}
