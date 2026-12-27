package com.pgoogol.reels.domain.analysis;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AnalysisResultTest {

    @Test
    @DisplayName("przepis bez składników i kroków nie jest poprawnym wynikiem")
    void constructor_whenRecipeIsMissing_throws() {

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() ->
            new AnalysisResult("RECIPE", Optional.empty(), "Ciasto", "Opis", List.of(), List.of(),
                0.5, Optional.empty()));
    }
}
