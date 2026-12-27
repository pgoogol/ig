package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.Ingredient;
import com.pgoogol.reels.domain.analysis.Recipe;
import java.util.List;
import java.util.Optional;

public final class AnalysisFixtures {

    private AnalysisFixtures() {

    }

    /** Przepis z polskimi znakami i pustymi polami, bo na nich zapis do bazy najłatwiej psuje. */
    public static Analyzed recipe() {

        Ingredient flour = new Ingredient("mąka", Optional.of("1/2"), Optional.of("szklanki"),
            Optional.empty());
        Recipe recipe = new Recipe(Optional.of(4), Optional.empty(), List.of(flour),
            List.of("Wymieszaj."), List.of("czas pieczenia"));
        AnalysisResult result = new AnalysisResult("RECIPE", Optional.empty(), "Żurek",
            "Zupa na zakwasie.", List.of(), List.of("zupa"), 0.9, Optional.of(recipe));
        return new Analyzed(result, "gemini-test", "v1");
    }
}
