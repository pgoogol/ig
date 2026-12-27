package com.pgoogol.reels.analysis.gemini;

import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Wszystko, co model dostaje oprócz filmu. Instrukcja i schemat są stałe. To, co zmienia
 * się między rolkami, idzie osobno jako dane.
 */
@Component
public class AnalysisPrompt {

    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;
    private final String instruction;
    private final Map<String, Object> schema;

    /** Nieznana wersja promptu ma zatrzymać aplikację przy starcie, a nie przy pierwszej rolce. */
    public AnalysisPrompt(GeminiProperties properties, JsonMapper jsonMapper) throws IOException {

        this.jsonMapper = jsonMapper;
        String directory = "llm/reel-analysis/" + properties.promptVersion();
        instruction = read(directory + "/prompt.txt");
        String schemaJson = read(directory + "/schema.json");
        schema = jsonMapper.readValue(schemaJson, JSON_OBJECT);
    }

    public String instruction() {

        return instruction;
    }

    public Map<String, Object> schema() {

        return schema;
    }

    /** Dane w JSON, żeby cudzysłowy i nagłówki z opisu nie wyglądały jak dalszy ciąg instrukcji. */
    public String describe(AnalysisRequest request) {

        ReelContext context =
            new ReelContext(request.caption(), request.collection(), request.knownTypes());
        return jsonMapper.writeValueAsString(context);
    }

    private static String read(String path) throws IOException {

        ClassPathResource resource = new ClassPathResource(path);
        return resource.getContentAsString(StandardCharsets.UTF_8);
    }

    private record ReelContext(Optional<String> caption, Optional<String> collection,
                               List<String> knownTypes) {
    }
}
