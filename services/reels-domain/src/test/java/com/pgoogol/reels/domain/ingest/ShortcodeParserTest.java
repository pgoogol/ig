package com.pgoogol.reels.domain.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShortcodeParserTest {

    private final ShortcodeParser parser = new ShortcodeParser();

    @ParameterizedTest
    @DisplayName("każda postać adresu rolki daje ten sam identyfikator")
    @ValueSource(strings = {
        "https://www.instagram.com/reel/DehZj9wggt0/",
        "https://www.instagram.com/reel/DehZj9wggt0",
        "https://www.instagram.com/reel/DehZj9wggt0/?igsh=MWx0dGk5eQ==",
        "https://www.instagram.com/reels/DehZj9wggt0/",
        "https://www.instagram.com/p/DehZj9wggt0/?img_index=1",
        "https://www.instagram.com/tv/DehZj9wggt0/",
        "https://www.instagram.com/natgeo/reel/DehZj9wggt0/",
        "https://m.instagram.com/reel/DehZj9wggt0/#komentarze",
        "http://instagram.com/reel/DehZj9wggt0",
        "instagram.com/reel/DehZj9wggt0",
        "HTTPS://WWW.INSTAGRAM.COM/reel/DehZj9wggt0/",
        "Zobacz to: https://www.instagram.com/reel/DehZj9wggt0/, super przepis"
    })
    void parse_whenTextHasReelLink_returnsShortcode(String text) {

        // when
        Optional<Shortcode> shortcode = parser.parse(text);

        // then
        assertThat(shortcode).contains(new Shortcode("DehZj9wggt0"));
    }

    @ParameterizedTest
    @DisplayName("tekst bez linku do rolki nie daje identyfikatora")
    @ValueSource(strings = {
        "",
        "cześć",
        "https://www.instagram.com/natgeo/",
        "https://www.instagram.com/reel/",
        "https://www.instagram.com/stories/natgeo/3500123456789012345/",
        "https://www.instagram.com/share/reel/BAbcdEfGhI",
        "https://www.instagram.com/share/p/BAbcdEfGhI",
        "https://www.instagram.com/reels/audio/1234567890/",
        "https://evilinstagram.com/reel/DehZj9wggt0/",
        "https://www.instagram.com.evil.pl/reel/DehZj9wggt0/",
        "https://www.tiktok.com/@natgeo/video/7300000000000000000"
    })
    void parse_whenTextHasNoReelLink_returnsEmpty(String text) {

        // when
        Optional<Shortcode> shortcode = parser.parse(text);

        // then
        assertThat(shortcode).isEmpty();
    }

    @Test
    @DisplayName("zbiera wszystkie rolki po kolei, a powtórzoną raz")
    void parseAll_whenTextHasManyLinks_returnsDistinctInOrder() {

        // given
        String text = """
            Na weekend: https://www.instagram.com/reel/BBBBBBBBBBB/?igsh=1 i
            https://www.instagram.com/p/AAAAAAAAAAA/, a potem jeszcze raz
            https://www.instagram.com/reel/BBBBBBBBBBB/""";

        // when
        List<Shortcode> shortcodes = parser.parseAll(text);

        // then
        assertThat(shortcodes)
            .containsExactly(new Shortcode("BBBBBBBBBBB"), new Shortcode("AAAAAAAAAAA"));
    }

    @Test
    @DisplayName("z kilku linków bierze pierwszy")
    void parse_whenTextHasTwoLinks_returnsFirst() {

        // given
        String text = """
            https://www.instagram.com/reel/AAAAAAAAAAA/
            https://www.instagram.com/reel/BBBBBBBBBBB/""";

        // when
        Optional<Shortcode> shortcode = parser.parse(text);

        // then
        assertThat(shortcode).contains(new Shortcode("AAAAAAAAAAA"));
    }
}
