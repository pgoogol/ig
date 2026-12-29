package com.pgoogol.reels.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TelegramNoteFormatterTest {

    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");
    private static final int MAX_LENGTH = 4096;

    private final TelegramNoteFormatter formatter = new TelegramNoteFormatter();

    @Test
    @DisplayName("krótka notatka mieści się w jednej wiadomości")
    void format_whenNoteIsShort_returnsSingleMessage() {

        // given
        NoteSection places = new NoteSection("Miejsca", false,
            List.of("Morskie Oko: 9 km od parkingu", "Kuźnice"));
        NoteSection plan = new NoteSection("Plan dnia", true,
            List.of("Wjedź kolejką o 8:00.", "Zejdź przez Halę."));

        // when
        List<String> messages = formatter.format(note(places, plan), SHORTCODE);

        // then
        assertThat(messages).containsExactly("""
            <b>Tatry w jeden dzień</b>

            Trasa dla początkujących.

            <b>Miejsca</b>
            • Morskie Oko: 9 km od parkingu
            • Kuźnice

            <b>Plan dnia</b>
            1. Wjedź kolejką o 8:00.
            2. Zejdź przez Halę.

            <b>Czego brakuje</b>
            • cena biletu

            https://www.instagram.com/reel/DehZj9wggt0/""");
    }

    @Test
    @DisplayName("znaki specjalne z rolki nie udają znaczników")
    void format_whenTextHasSpecialCharacters_escapesThem() {

        // given
        NoteSection tricky = new NoteSection("Sól & pieprz", false,
            List.of("piecz <b>bez</b> termoobiegu w > 180°C"));

        // when
        List<String> messages = formatter.format(note(tricky), SHORTCODE);

        // then
        assertThat(messages).singleElement().asString().contains("""
            <b>Sól &amp; pieprz</b>
            • piecz &lt;b&gt;bez&lt;/b&gt; termoobiegu w &gt; 180°C""");
    }

    @Test
    @DisplayName("długa notatka dzieli się między sekcjami")
    void format_whenNoteIsLong_splitsBetweenSections() {

        // given
        NoteSection first = new NoteSection("Pierwsza", false, items(30));
        NoteSection second = new NoteSection("Druga", false, items(30));

        // when
        List<String> messages = formatter.format(note(first, second), SHORTCODE);

        // then
        assertThat(messages).hasSize(2).allMatch(message -> message.length() <= MAX_LENGTH);
        assertThat(messages.getFirst()).startsWith("<b>Tatry").contains("<b>Pierwsza</b>");
        assertThat(messages.getLast()).startsWith("<b>Druga</b>").endsWith(SHORTCODE.url());
    }

    @Test
    @DisplayName("sekcja dłuższa niż cała wiadomość dzieli się między punktami i niczego nie gubi")
    void format_whenSectionIsTooLong_splitsBetweenItems() {

        // given
        NoteSection huge = new NoteSection("Kroki", true, items(100));

        // when
        List<String> messages = formatter.format(note(huge), SHORTCODE);

        // then
        assertThat(messages).hasSizeGreaterThan(2)
            .allMatch(message -> message.length() <= MAX_LENGTH);
        assertThat(String.join("\n", messages).lines().filter(line -> line.endsWith("krok.")))
            .hasSize(100);
    }

    /** Sto znaków na punkt, więc 30 punktów mieści się w wiadomości, a 60 już nie. */
    private static List<String> items(int count) {

        String item = "x".repeat(94) + " krok.";
        return Collections.nCopies(count, item);
    }

    private static AnalysisResult note(NoteSection... sections) {

        return new AnalysisResult("Podróże", "Tatry w jeden dzień", "Trasa dla początkujących.",
            List.of(sections), List.of("cena biletu"), List.of("tatry"), 0.9);
    }
}
