package com.pgoogol.reels.analysis.gemini;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.ContentType;
import com.pgoogol.reels.domain.analysis.Ingredient;
import com.pgoogol.reels.domain.analysis.Recipe;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AnalysisPromptTest {

    private final JsonMapper jsonMapper = new JsonMapper();

    @Test
    @DisplayName("schemat ma te same pola co klasy wyniku i wymaga każdego z nich")
    void schemaFor_always_matchesDomainRecords() throws Exception {

        // given
        AnalysisPrompt prompt = promptInVersion("v1");

        // when
        JsonNode schema = jsonMapper.valueToTree(
            prompt.schemaFor(List.of(new ContentType("RECIPE", "Przepis"))));

        // then
        JsonNode recipe = schema.at("/properties/recipe");
        JsonNode ingredient = recipe.at("/properties/ingredients/items");
        assertAll(
            () -> assertSchemaDescribes(schema, AnalysisResult.class),
            () -> assertSchemaDescribes(recipe, Recipe.class),
            () -> assertSchemaDescribes(ingredient, Ingredient.class));
    }

    @Test
    @DisplayName("nieznana wersja promptu wychodzi na jaw przy starcie")
    void constructor_whenVersionDoesNotExist_throws() {

        // when / then
        assertThatThrownBy(() -> promptInVersion("v0")).isInstanceOf(IOException.class);
    }

    private AnalysisPrompt promptInVersion(String version) throws IOException {

        GeminiProperties properties = new GeminiProperties("", "", "", "", version, Path.of("."),
            Duration.ofSeconds(1));
        return new AnalysisPrompt(properties, jsonMapper);
    }

    private static void assertSchemaDescribes(JsonNode schema, Class<? extends Record> type) {

        List<String> components =
            Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).toList();
        JsonNode properties = schema.path("properties");
        List<String> required = schema.path("required").values().stream()
            .map(JsonNode::stringValue)
            .toList();
        assertThat(properties.propertyNames()).containsExactlyInAnyOrderElementsOf(components);
        assertThat(required).containsExactlyInAnyOrderElementsOf(components);
    }
}
