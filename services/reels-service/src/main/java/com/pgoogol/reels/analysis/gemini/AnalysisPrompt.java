package com.pgoogol.reels.analysis.gemini;

import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.analysis.ContentType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Wszystko, co model dostaje oprócz filmu. Instrukcja jest stała. To, co zmienia
 * się między rolkami, idzie osobno jako dane.
 */
@Component
public class AnalysisPrompt {

    private static final TypeReference<Map<String, Object>> JSON_OBJECT = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;
    private final String instruction;
    private final JsonNode schema;

    /** Nieznana wersja promptu ma zatrzymać aplikację przy starcie, a nie przy pierwszej rolce. */
    public AnalysisPrompt(GeminiProperties properties, JsonMapper jsonMapper) throws IOException {

        this.jsonMapper = jsonMapper;
        String directory = "llm/reel-analysis/" + properties.promptVersion();
        instruction = read(directory + "/prompt.txt");
        schema = jsonMapper.readTree(read(directory + "/schema.json"));
    }

    public String instruction() {

        return instruction;
    }

    /** Dane w JSON, żeby cudzysłowy i nagłówki z opisu nie wyglądały jak dalszy ciąg instrukcji. */
    public String describe(AnalysisRequest request) {

        ReelContext context = new ReelContext(request.caption(), request.collection());
        return jsonMapper.writeValueAsString(context);
    }

    /** Model może wybrać tylko typ ze słownika. */
    public Map<String, Object> schemaFor(List<ContentType> contentTypes) {

        JsonNode complete = schema.deepCopy();
        ObjectNode type = (ObjectNode) complete.at("/properties/type");
        ArrayNode codes = type.putArray("enum");
        contentTypes.forEach(contentType -> codes.add(contentType.code()));
        String names = contentTypes.stream()
            .map(contentType -> contentType.code() + ": " + contentType.name())
            .collect(Collectors.joining(", "));
        type.put("description", names);
        return jsonMapper.convertValue(complete, JSON_OBJECT);
    }

    private static String read(String path) throws IOException {

        ClassPathResource resource = new ClassPathResource(path);
        return resource.getContentAsString(StandardCharsets.UTF_8);
    }

    private record ReelContext(Optional<String> caption, Optional<String> collection) {
    }
}
