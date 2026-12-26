package com.pgoogol.reels.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param apiToken token dla REST; pusty zamyka API, za krótki zatrzymuje start
 */
@ConfigurationProperties(prefix = "reels.security")
public record ApiSecurityProperties(@DefaultValue("") String apiToken) {

    static final int MIN_TOKEN_LENGTH = 32;

    public ApiSecurityProperties {

        boolean tooShort = !apiToken.isBlank() && apiToken.length() < MIN_TOKEN_LENGTH;
        if (tooShort) {

            throw new IllegalArgumentException(
                "REELS_API_TOKEN musi mieć co najmniej %d znaków".formatted(MIN_TOKEN_LENGTH));
        }
    }

    public boolean hasToken() {

        return !apiToken.isBlank();
    }

    /** Token nie może trafić do logów razem z konfiguracją. */
    @Override
    public String toString() {

        return "ApiSecurityProperties[hasToken=%s]".formatted(hasToken());
    }
}
