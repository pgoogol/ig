package com.pgoogol.reels.domain.ingest;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Identyfikator rolki z adresu, np. {@code DehZj9wggt0}. Wielkość liter ma
 * znaczenie. Istniejąca instancja zawiera tylko bezpieczne znaki, więc można z
 * niej budować adres i nazwę pliku.
 */
public record Shortcode(String value) {

    static final String PATTERN = "[A-Za-z0-9_-]{5,64}";

    private static final Pattern VALID = Pattern.compile(PATTERN);

    public Shortcode {

        Objects.requireNonNull(value, "value");
        Matcher matcher = VALID.matcher(value);
        if (!matcher.matches()) {

            throw new IllegalArgumentException("Niepoprawny identyfikator rolki: " + value);
        }
    }

    /** Link bez parametrów, taki sam dla każdej postaci adresu tej rolki. */
    public String url() {

        return "https://www.instagram.com/reel/" + value + "/";
    }
}
