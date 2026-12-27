package com.pgoogol.reels.domain.render;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.Ingredient;
import com.pgoogol.reels.domain.analysis.Recipe;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Notatka w Markdownie. Przepis ma własny układ, wszystkie pozostałe typy wspólny.
 * Puste części znikają razem z nagłówkiem.
 */
public class MarkdownFormatter {

    public String format(AnalysisResult result, Shortcode shortcode) {

        Stream<String> header = Stream.of("# " + result.title(), result.summary());
        Stream<String> body = result.recipe()
            .map(MarkdownFormatter::recipeBlocks)
            .orElseGet(() -> Stream.of(bullets(result.points())));
        Stream<String> link =
            Stream.of("[Rolka na Instagramie](%s)".formatted(shortcode.url()));
        return Stream.of(header, body, link)
            .flatMap(Function.identity())
            .filter(block -> !block.isEmpty())
            .collect(Collectors.joining("\n\n", "", "\n"));
    }

    private static Stream<String> recipeBlocks(Recipe recipe) {

        List<Ingredient> ingredients = recipe.ingredients();
        List<String> ingredientLines =
            ingredients.stream().map(MarkdownFormatter::describe).toList();
        return Stream.of(
            servingsAndTime(recipe),
            section("Składniki", bullets(ingredientLines)),
            section("Przygotowanie", numbered(recipe.steps())),
            section("Czego brakuje", bullets(recipe.missingInfo())));
    }

    private static String servingsAndTime(Recipe recipe) {

        Optional<String> servings = recipe.servings().map("Porcje: %d"::formatted);
        Optional<String> time = recipe.totalTimeMin().map("Czas: %d min"::formatted);
        return join(" · ", servings, time);
    }

    /** Na przykład {@code sos sojowy: 2 łyżki (jasny)}. */
    private static String describe(Ingredient ingredient) {

        String quantity = join(" ", ingredient.amount(), ingredient.unit());
        String note = ingredient.note().map(" (%s)"::formatted).orElse("");
        if (quantity.isEmpty()) {

            return ingredient.name() + note;
        }
        return ingredient.name() + ": " + quantity + note;
    }

    @SafeVarargs
    private static String join(String separator, Optional<String>... parts) {

        return Stream.of(parts)
            .flatMap(Optional::stream)
            .collect(Collectors.joining(separator));
    }

    private static String section(String heading, String content) {

        if (content.isEmpty()) {

            return "";
        }
        return "## " + heading + "\n\n" + content;
    }

    private static String bullets(List<String> items) {

        return items.stream().map("- "::concat).collect(Collectors.joining("\n"));
    }

    private static String numbered(List<String> items) {

        return IntStream.range(0, items.size())
            .mapToObj(index -> "%d. %s".formatted(index + 1, items.get(index)))
            .collect(Collectors.joining("\n"));
    }
}
