package com.pgoogol.reels.domain.render;

import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MarkdownFormatterTest {

    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");

    private final MarkdownFormatter formatter = new MarkdownFormatter();

    @Test
    @DisplayName("notatka ma sekcje w kolejności od modelu, potem braki i link do rolki")
    void format_whenNoteHasSections_rendersThemInOrder() {

        // given
        NoteSection places = new NoteSection("Miejsca", false,
            List.of("Morskie Oko: 9 km od parkingu", "Kuźnice: dolna stacja kolejki"));
        NoteSection plan = new NoteSection("Plan dnia", true,
            List.of("Wjedź kolejką o 8:00.", "Zejdź przez Halę Gąsienicową."));
        AnalysisResult result = note(List.of(places, plan), List.of("cena biletu na kolejkę"));

        // when
        String markdown = formatter.format(result, SHORTCODE);

        // then
        assertThat(markdown).isEqualTo("""
            # Tatry w jeden dzień

            Trasa dla początkujących, około 6 godzin.

            ## Miejsca

            - Morskie Oko: 9 km od parkingu
            - Kuźnice: dolna stacja kolejki

            ## Plan dnia

            1. Wjedź kolejką o 8:00.
            2. Zejdź przez Halę Gąsienicową.

            ## Czego brakuje

            - cena biletu na kolejkę

            [Rolka na Instagramie](https://www.instagram.com/reel/DehZj9wggt0/)
            """);
    }

    @Test
    @DisplayName("pusta sekcja i pusta lista braków znikają razem z nagłówkiem")
    void format_whenPartsAreEmpty_skipsThem() {

        // given
        NoteSection empty = new NoteSection("Miejsca", false, List.of());
        AnalysisResult result = note(List.of(empty), List.of());

        // when
        String markdown = formatter.format(result, SHORTCODE);

        // then
        assertThat(markdown).isEqualTo("""
            # Tatry w jeden dzień

            Trasa dla początkujących, około 6 godzin.

            [Rolka na Instagramie](https://www.instagram.com/reel/DehZj9wggt0/)
            """);
    }

    private static AnalysisResult note(List<NoteSection> sections, List<String> missingInfo) {

        return new AnalysisResult("Podróże", "Tatry w jeden dzień",
            "Trasa dla początkujących, około 6 godzin.", sections, missingInfo,
            List.of("tatry", "góry"), 0.9);
    }
}
