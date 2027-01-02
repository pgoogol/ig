package com.pgoogol.reels.domain.ingest;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Znajduje w tekście linki do rolek. Rozumie {@code /reel/}, {@code /reels/},
 * {@code /p/} i {@code /tv/}, także z nazwą użytkownika w ścieżce i z parametrami.
 *
 * <p>Pomija {@code /reels/audio/…}, czyli stronę ścieżki dźwiękowej, i {@code /share/…}, bo taki
 * link ma inny kod niż rolka. Zamienia go wcześniej
 * {@link com.pgoogol.reels.domain.port.ShareLinkResolver}.</p>
 */
public class ShortcodeParser {

    private static final Pattern REEL_LINK = Pattern.compile("""
        (?<![\\w.-])(?:www\\.|m\\.)?instagram\\.com/\
        (?:(?!share/)[^/\\s?#]+/)?\
        (?:reels?(?!/audio/)|p|tv)/\
        (?<code>%s)(?![A-Za-z0-9_-])""".formatted(Shortcode.PATTERN), Pattern.CASE_INSENSITIVE);

    /** Pierwsza rolka z tekstu. */
    public Optional<Shortcode> parse(String text) {

        List<Shortcode> shortcodes = parseAll(text);
        return shortcodes.stream().findFirst();
    }

    /** Rolki w kolejności linków, każda raz. */
    public List<Shortcode> parseAll(String text) {

        Objects.requireNonNull(text, "text");
        Matcher matcher = REEL_LINK.matcher(text);
        return matcher.results()
            .map(link -> link.group("code"))
            .map(Shortcode::new)
            .distinct()
            .toList();
    }
}
