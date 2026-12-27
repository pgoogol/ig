package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Optional;

/**
 * @param servings    liczba porcji albo sztuk
 * @param missingInfo czego rolka nie podaje, np. ilości sosu
 */
public record Recipe(Optional<Integer> servings, Optional<Integer> totalTimeMin,
                     List<Ingredient> ingredients, List<String> steps,
                     List<String> missingInfo) {

    public Recipe {

        ingredients = List.copyOf(ingredients);
        steps = List.copyOf(steps);
        missingInfo = List.copyOf(missingInfo);
    }
}
