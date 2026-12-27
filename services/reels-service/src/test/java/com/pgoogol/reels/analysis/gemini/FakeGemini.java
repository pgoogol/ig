package com.pgoogol.reels.analysis.gemini;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.delete;
import static com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.jsonResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Serwer, który udaje Gemini. Odpowiedzi mają kształt nagrany z prawdziwego API 27.12.2026. */
final class FakeGemini extends WireMockExtension {

    private static final String FILE = "/v1/files/4sawr82jorrq";
    private static final String QUESTION = "/v1/interactions";
    private static final String UPLOAD_START = "/upload/v1/files";
    private static final String UPLOAD_CONTENT = "/upload/v1/session";

    private final JsonMapper jsonMapper = new JsonMapper();

    FakeGemini() {

        super(newInstance().options(wireMockConfig().dynamicPort()));
    }

    void acceptsVideo(String state) {

        stubFor(post(urlPathEqualTo(UPLOAD_START)).willReturn(aResponse()
            .withHeader("X-Goog-Upload-Status", "active")
            .withHeader("X-Goog-Upload-URL", baseUrl() + UPLOAD_CONTENT + "?id=1")));
        stubFor(post(urlPathEqualTo(UPLOAD_CONTENT)).willReturn(
            okJson("{\"file\": %s}".formatted(file(state)))
                .withHeader("X-Goog-Upload-Status", "final")));
        stubFor(delete(FILE).willReturn(okJson("{}")));
    }

    void refusesVideo(int status, String body) {

        stubFor(post(urlPathEqualTo(UPLOAD_START)).willReturn(jsonResponse(body, status)));
    }

    void reportsVideo(String state) {

        stubFor(get(FILE).willReturn(okJson(file(state))));
    }

    void cannotDeleteVideo() {

        stubFor(delete(FILE).willReturn(aResponse().withStatus(500)));
    }

    void answers(String text) {

        stubFor(post(QUESTION).willReturn(answer(text)));
    }

    void answersAfter(Duration delay, String text) {

        int milliseconds = Math.toIntExact(delay.toMillis());
        stubFor(post(QUESTION).willReturn(answer(text).withFixedDelay(milliseconds)));
    }

    void refuses(int status, String code, String message) {

        String body = """
            {"error": {"message": "%s", "code": "%s"}}""".formatted(message, code);
        stubFor(post(QUESTION).willReturn(jsonResponse(body, status)));
    }

    boolean hasReceivedVideo() {

        return !findAll(postRequestedFor(urlPathEqualTo(UPLOAD_CONTENT))).isEmpty();
    }

    void verifySingleQuestion() {

        verify(1, question());
    }

    void verifyVideoDeleted() {

        verify(1, deleteRequestedFor(urlEqualTo(FILE)));
    }

    static RequestPatternBuilder question() {

        return postRequestedFor(urlEqualTo(QUESTION));
    }

    private ResponseDefinitionBuilder answer(String text) {

        Map<String, Object> thought = Map.of("type", "thought", "signature", "EsYBCsMB");
        Map<String, Object> output = Map.of("type", "model_output",
            "content", List.of(Map.of("type", "text", "text", text)));
        Map<String, Object> interaction = Map.of("object", "interaction", "status", "completed",
            "model", "gemini-test", "steps", List.of(thought, output));
        return okJson(jsonMapper.writeValueAsString(interaction));
    }

    private static String file(String state) {

        return """
            {"name": "files/4sawr82jorrq", "mimeType": "video/mp4", "state": "%s",
             "uri": "https://generativelanguage.googleapis.com/v1/files/4sawr82jorrq"}"""
            .formatted(state);
    }
}
