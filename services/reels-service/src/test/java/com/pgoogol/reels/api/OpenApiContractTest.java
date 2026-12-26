package com.pgoogol.reels.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.pgoogol.reels.IntegrationTest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.yaml.snakeyaml.Yaml;

/**
 * Kontrakt z {@code contracts/openapi/reels.yaml} jest źródłem prawdy, a ten test
 * pilnuje, żeby kod od niego nie odjechał. Porównuje operacje, nazwy parametrów i
 * nazwy pól w schematach. Zapisu typów nie porównuje, bo springdoc renderuje je
 * inaczej, niż pisze się je ręcznie.
 */
@IntegrationTest
class OpenApiContractTest {

    private static final Path CONTRACT = Path.of("..", "..", "contracts", "openapi", "reels.yaml");
    private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");

    /** Springdoc nazywa stronę listy po klasie generycznej. */
    private static final Map<String, String> GENERATED_NAMES =
        Map.of("PageResponseReelSummaryResponse", "PageReelSummaryResponse");

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("kod wystawia te same operacje z tymi samymi parametrami co kontrakt")
    void generatedSpec_hasSameOperationsAsContract() throws Exception {

        // given
        Map<String, Object> contract = contract();

        // when
        Map<String, Object> generated = generatedSpec();

        // then
        assertThat(parametersByOperation(generated)).isEqualTo(parametersByOperation(contract));
    }

    @Test
    @DisplayName("schematy obiektów mają te same pola co kontrakt")
    void generatedSpec_hasSameSchemaFieldsAsContract() throws Exception {

        // given
        Map<String, Object> contract = contract();

        // when
        Map<String, Object> generated = generatedSpec();

        // then
        assertThat(fieldsBySchema(generated)).isEqualTo(fieldsBySchema(contract));
    }

    private Map<String, Object> contract() throws IOException {

        String yaml = Files.readString(CONTRACT);
        return new Yaml().load(yaml);
    }

    /** JSON jest poprawnym YAML-em, więc oba dokumenty czyta ten sam parser. */
    private Map<String, Object> generatedSpec() throws Exception {

        MvcResult result = mockMvc.perform(get("/v3/api-docs")
                .header(HttpHeaders.AUTHORIZATION, IntegrationTest.BEARER))
            .andReturn();
        MockHttpServletResponse response = result.getResponse();
        String json = response.getContentAsString(StandardCharsets.UTF_8);
        return new Yaml().load(json);
    }

    /** Klucz to metoda ze ścieżką, np. {@code get /reels/api/v1/reels}. */
    private static Map<String, Set<String>> parametersByOperation(Map<String, Object> spec) {

        Map<String, Set<String>> operations = new TreeMap<>();
        Map<String, Object> paths = object(spec, "paths");
        paths.forEach((path, item) -> collectOperations(path, asObject(item), operations));
        return operations;
    }

    private static void collectOperations(String path, Map<String, Object> item,
                                          Map<String, Set<String>> operations) {

        item.forEach((method, operation) -> {

            if (METHODS.contains(method)) {

                operations.put(method + " " + path, parameterNames(asObject(operation)));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static Set<String> parameterNames(Map<String, Object> operation) {

        List<Map<String, Object>> parameters =
            (List<Map<String, Object>>) operation.getOrDefault("parameters", List.of());
        return parameters.stream()
            .map(parameter -> (String) parameter.get("name"))
            .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Map<String, Set<String>> fieldsBySchema(Map<String, Object> spec) {

        Map<String, Set<String>> fields = new TreeMap<>();
        Map<String, Object> components = object(spec, "components");
        Map<String, Object> schemas = object(components, "schemas");
        schemas.forEach((name, schema) -> collectFields(name, asObject(schema), fields));
        return fields;
    }

    private static void collectFields(String name, Map<String, Object> schema,
                                      Map<String, Set<String>> fields) {

        Map<String, Object> properties = object(schema, "properties");
        if (!properties.isEmpty()) {

            String contractName = GENERATED_NAMES.getOrDefault(name, name);
            fields.put(contractName, new TreeSet<>(properties.keySet()));
        }
    }

    private static Map<String, Object> object(Map<String, Object> parent, String key) {

        Object value = parent.getOrDefault(key, Map.of());
        return asObject(value);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Object value) {

        return (Map<String, Object>) value;
    }
}
