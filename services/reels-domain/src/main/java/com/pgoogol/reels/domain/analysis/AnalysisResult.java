package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Notatka z rolki, wspólna dla wszystkich typów. Własne pola ma tylko przepis.
 *
 * @param type          kod ze słownika typów materiałów
 * @param suggestedType czym jest materiał, którego typu nie ma w słowniku
 * @param points        najważniejsze informacje; w przepisie puste
 * @param confidence    od 0 do 1, według samego modelu
 */
public record AnalysisResult(String type, Optional<String> suggestedType, String title,
                             String summary, List<String> points, List<String> tags,
                             double confidence, Optional<Recipe> recipe) {

    private static final String RECIPE = "RECIPE";

    public AnalysisResult {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(summary, "summary");
        points = List.copyOf(points);
        tags = List.copyOf(tags);
        boolean emptyRecipe = Objects.equals(type, RECIPE) && recipe.isEmpty();
        if (emptyRecipe) {

            throw new IllegalArgumentException("Przepis bez składników i kroków");
        }
    }
}
