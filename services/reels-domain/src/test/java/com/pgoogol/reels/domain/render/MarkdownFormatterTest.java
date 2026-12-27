package com.pgoogol.reels.domain.render;

import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.Ingredient;
import com.pgoogol.reels.domain.analysis.Recipe;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MarkdownFormatterTest {

    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");

    private final MarkdownFormatter formatter = new MarkdownFormatter();

    @Test
    @DisplayName("przepis ma porcje, składniki, kroki, braki i link do rolki")
    void format_whenResultHasRecipe_usesRecipeLayout() {

        // given
        Recipe recipe = new Recipe(Optional.of(2), Optional.of(25),
            List.of(
                ingredient("filet z kurczaka", "400", "g", "pokrojony w kostkę"),
                ingredient("jajka", "2", null, null),
                ingredient("sól", null, "szczypta", null),
                ingredient("natka", null, null, "do podania"),
                ingredient("sos sojowy", null, null, null)),
            List.of("Pokrój kurczaka w kostkę.", "Smaż 5 minut."),
            List.of("ilość sosu sojowego"));

        // when
        String markdown = formatter.format(recipeResult(recipe), SHORTCODE);

        // then
        assertThat(markdown).isEqualTo("""
            # Kurczak teriyaki

            Szybki obiad z jednej patelni.

            Porcje: 2 · Czas: 25 min

            ## Składniki

            - filet z kurczaka: 400 g (pokrojony w kostkę)
            - jajka: 2
            - sól: szczypta
            - natka (do podania)
            - sos sojowy

            ## Przygotowanie

            1. Pokrój kurczaka w kostkę.
            2. Smaż 5 minut.

            ## Czego brakuje

            - ilość sosu sojowego

            [Rolka na Instagramie](https://www.instagram.com/reel/DehZj9wggt0/)
            """);
    }

    @Test
    @DisplayName("czego przepis nie podaje, tego nie ma w notatce, razem z nagłówkiem")
    void format_whenRecipePartsAreEmpty_skipsThem() {

        // given
        Recipe recipe = new Recipe(Optional.empty(), Optional.of(10),
            List.of(ingredient("jajka", "2", null, null)), List.of(), List.of());

        // when
        String markdown = formatter.format(recipeResult(recipe), SHORTCODE);

        // then
        assertThat(markdown).isEqualTo("""
            # Kurczak teriyaki

            Szybki obiad z jednej patelni.

            Czas: 10 min

            ## Składniki

            - jajka: 2

            [Rolka na Instagramie](https://www.instagram.com/reel/DehZj9wggt0/)
            """);
    }

    @Test
    @DisplayName("każdy inny typ ma tytuł, podsumowanie, punkty i link")
    void format_whenResultHasNoRecipe_usesCommonLayout() {

        // given
        AnalysisResult result = new AnalysisResult("TIP", Optional.empty(), "Szarpany kurczak",
            "Sposób na szybkie rozdrobnienie mięsa.", List.of("Włóż mięso do worka.", "Ugniataj."),
            List.of("kurczak"), 0.9, Optional.empty());

        // when
        String markdown = formatter.format(result, SHORTCODE);

        // then
        assertThat(markdown).isEqualTo("""
            # Szarpany kurczak

            Sposób na szybkie rozdrobnienie mięsa.

            - Włóż mięso do worka.
            - Ugniataj.

            [Rolka na Instagramie](https://www.instagram.com/reel/DehZj9wggt0/)
            """);
    }

    private static AnalysisResult recipeResult(Recipe recipe) {

        return new AnalysisResult("RECIPE", Optional.empty(), "Kurczak teriyaki",
            "Szybki obiad z jednej patelni.", List.of(), List.of("obiad"), 0.9,
            Optional.of(recipe));
    }

    private static Ingredient ingredient(String name, String amount, String unit, String note) {

        return new Ingredient(name, Optional.ofNullable(amount), Optional.ofNullable(unit),
            Optional.ofNullable(note));
    }
}
