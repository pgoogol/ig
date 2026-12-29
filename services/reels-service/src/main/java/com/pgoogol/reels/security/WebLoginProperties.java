package com.pgoogol.reels.security;

import java.util.regex.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param passwordHash skrót BCrypt hasła do przeglądarki; pusty wyłącza logowanie, a
 *                     zniekształcony zatrzymuje start
 */
@ConfigurationProperties(prefix = "reels.web-login")
public record WebLoginProperties(@DefaultValue("") String passwordHash) {

    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./0-9A-Za-z]{53}");

    public WebLoginProperties {

        boolean malformed = !passwordHash.isBlank() && !BCRYPT.matcher(passwordHash).matches();
        if (malformed) {

            throw new IllegalArgumentException(
                "REELS_WEB_PASSWORD_HASH nie jest skrótem BCrypt, np. $2a$14$ i 53 znaki");
        }
    }

    public boolean isEnabled() {

        return !passwordHash.isBlank();
    }

    /** Skrót nie może trafić do logów razem z konfiguracją. */
    @Override
    public String toString() {

        return "WebLoginProperties[isEnabled=%s]".formatted(isEnabled());
    }
}
