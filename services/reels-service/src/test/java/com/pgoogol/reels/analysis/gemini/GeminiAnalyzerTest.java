package com.pgoogol.reels.analysis.gemini;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.ServiceUnavailable;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class GeminiAnalyzerTest {

    @RegisterExtension
    private static final FakeGemini GEMINI = new FakeGemini();

    private static final AnalysisRequest REQUEST = new AnalysisRequest("DehZj9wggt0.mp4",
        Optional.of("Mój \"plan\" 🏔"), Optional.of("Na weekend"),
        List.of("Przepis", "Trening"));

    private static final String NOTE = """
        {"type": "Podróże", "title": "Tatry w jeden dzień", "summary": "Łatwa trasa.",
         "sections": [
           {"heading": "Plan dnia", "numbered": true, "items": ["Wjedź kolejką o 8:00."]},
           {"heading": "Koszty", "numbered": false, "items": ["parking: 40 zł"]}],
         "missingInfo": ["cena biletu"], "tags": ["góry"], "confidence": 0.9}""";

    @TempDir
    private Path directory;

    private GeminiAnalyzer analyzer;

    @BeforeEach
    void createAnalyzer() throws IOException {

        Files.writeString(directory.resolve("DehZj9wggt0.mp4"), "film");
        analyzer = analyzerFor(GEMINI.baseUrl(), Duration.ofSeconds(10));
        GEMINI.acceptsVideo("ACTIVE");
    }

    @Test
    @DisplayName("odpowiedź staje się notatką, także z typem, którego jeszcze nie było")
    void analyze_whenGeminiAnswers_returnsResult() {

        // given
        GEMINI.answers(NOTE);

        // when
        AnalysisOutcome outcome = analyzer.analyze(REQUEST);

        // then
        NoteSection plan = new NoteSection("Plan dnia", true, List.of("Wjedź kolejką o 8:00."));
        NoteSection costs = new NoteSection("Koszty", false, List.of("parking: 40 zł"));
        AnalysisResult result = new AnalysisResult("Podróże", "Tatry w jeden dzień",
            "Łatwa trasa.", List.of(plan, costs), List.of("cena biletu"), List.of("góry"), 0.9);
        assertThat(outcome).isEqualTo(new Analyzed(result, "gemini-test", "v1"));
        GEMINI.verifyVideoDeleted();
    }

    @Test
    @DisplayName("model dostaje film, opis i znane typy jako dane, a Google nic nie zapisuje")
    void analyze_whenAsking_sendsVideoContextAndSchema() {

        // given
        GEMINI.answers(NOTE);

        // when
        analyzer.analyze(REQUEST);

        // then
        GEMINI.verify(1, FakeGemini.question()
            .withHeader("x-goog-api-key", equalTo("test-key"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("gemini-test")))
            .withRequestBody(matchingJsonPath("$.store", equalTo("false")))
            .withRequestBody(matchingJsonPath("$.generation_config.thinking_level", equalTo("low")))
            .withRequestBody(matchingJsonPath("$.system_instruction", containing("Nie zgaduj")))
            .withRequestBody(matchingJsonPath("$.input[0].uri", containing("files/4sawr82jorrq")))
            .withRequestBody(matchingJsonPath("$.input[0].resolution", equalTo("high")))
            .withRequestBody(matchingJsonPath("$.input[1].text", equalTo("""
                {"caption":"Mój \\"plan\\" 🏔","collection":"Na weekend",\
                "knownTypes":["Przepis","Trening"]}""")))
            .withRequestBody(matchingJsonPath("$.response_format.schema.properties.sections")));
    }

    @Test
    @DisplayName("pytanie czeka, aż Google przetworzy film")
    void analyze_whenVideoIsProcessing_waitsBeforeAsking() {

        // given
        GEMINI.acceptsVideo("PROCESSING");
        GEMINI.reportsVideo("ACTIVE");
        GEMINI.answers(NOTE);

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(Analyzed.class);
    }

    @ParameterizedTest(name = "{0} {1}: {2}")
    @DisplayName("odmowa, która spotkałaby każdą rolkę, nie zużywa próby tej jednej")
    @CsvSource({
        "429, too_many_requests, Rate limit exceeded (limit: 20 requests per day on Free Tier)",
        "503, service_unavailable, gemini-test is currently experiencing high demand",
        "401, authentication, Invalid key",
        "402, payment_required, No credits",
        "403, permission_denied, Permission denied on the service",
        "404, not_found, Model 'gemini-test' not found"
    })
    void analyze_whenEveryReelWouldBeRefused_returnsServiceUnavailable(int status, String code,
                                                                       String message) {

        // given
        GEMINI.refuses(status, code, message);

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(ServiceUnavailable.class);
        GEMINI.verifyVideoDeleted();
    }

    @ParameterizedTest(name = "{0} {1}: {2}")
    @DisplayName("pozostałe odmowy zużywają jedną próbę i jedno zapytanie")
    @CsvSource({
        "429, too_many_requests, Rate limit exceeded (limit: 5 requests per minute on Free Tier)",
        "500, internal, Internal error encountered",
        "400, invalid_request, The video cannot be processed",
        "400, prohibited_content, Blocked"
    })
    void analyze_whenRefusalMayConcernThisReel_returnsTransient(int status, String code,
                                                                String message) {

        // given
        GEMINI.refuses(status, code, message);

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(Transient.class);
        GEMINI.verifySingleQuestion();
        GEMINI.verifyVideoDeleted();
    }

    @Test
    @DisplayName("zły klucz widać już przy wysyłaniu filmu")
    void analyze_whenKeyIsInvalid_returnsServiceUnavailable() {

        // given
        GEMINI.refusesVideo(400, """
            {"error": {"code": 400, "message": "API key not valid.", "status": "INVALID_ARGUMENT",
             "details": [{"@type": "type.googleapis.com/google.rpc.ErrorInfo",
                          "reason": "API_KEY_INVALID"}]}}""");

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(ServiceUnavailable.class);
    }

    @Test
    @DisplayName("brak sieci to nie wina rolki")
    void analyze_whenGeminiIsOffline_returnsServiceUnavailable() throws Exception {

        // given
        GeminiAnalyzer offline = analyzerFor("http://localhost:1", Duration.ofSeconds(10));

        // when / then
        assertThat(offline.analyze(REQUEST))
            .isEqualTo(new ServiceUnavailable("Brak połączenia z Gemini"));
    }

    @Test
    @DisplayName("zapytanie, które wisi za długo, zużywa próbę")
    void analyze_whenGeminiHangs_returnsTransient() throws Exception {

        // given
        GeminiAnalyzer impatient = analyzerFor(GEMINI.baseUrl(), Duration.ofMillis(500));
        GEMINI.answersAfter(Duration.ofSeconds(2), NOTE);

        // when / then
        assertThat(impatient.analyze(REQUEST))
            .isEqualTo(new Transient("Gemini nie odpowiedziało na czas"));
    }

    @ParameterizedTest
    @DisplayName("odpowiedź, której nie da się użyć, zużywa próbę")
    @ValueSource(strings = {
        "to nie jest JSON",
        "{\"type\": \"Trening\"}",
        ""
    })
    void analyze_whenAnswerIsUnusable_returnsTransient(String text) {

        // given
        GEMINI.answers(text);

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(Transient.class);
        GEMINI.verifyVideoDeleted();
    }

    @Test
    @DisplayName("nieudane kasowanie filmu nie psuje gotowej notatki")
    void analyze_whenVideoCannotBeDeleted_keepsResult() {

        // given
        GEMINI.answers(NOTE);
        GEMINI.cannotDeleteVideo();

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(Analyzed.class);
    }

    @Test
    @DisplayName("brak pliku na dysku zużywa próbę, więc rolka nie zapętli kolejki")
    void analyze_whenVideoFileIsMissing_returnsTransient() throws Exception {

        // given
        Files.delete(directory.resolve("DehZj9wggt0.mp4"));

        // when / then
        assertThat(analyzer.analyze(REQUEST)).isInstanceOf(Transient.class);
    }

    @Test
    @DisplayName("zamykanie aplikacji przerywa analizę i zostawia znacznik przerwania")
    void analyze_whenInterrupted_rethrowsAndKeepsInterruptFlag() {

        // given
        GEMINI.acceptsVideo("PROCESSING");
        GEMINI.reportsVideo("PROCESSING");
        Thread worker = Thread.currentThread();
        Thread.ofVirtual().start(() -> interruptOnceVideoArrives(worker));

        // when / then
        assertThatIllegalStateException().isThrownBy(() -> analyzer.analyze(REQUEST));
        assertThat(Thread.interrupted()).isTrue();
    }

    private static void interruptOnceVideoArrives(Thread worker) {

        while (!GEMINI.hasReceivedVideo()) {

            Thread.onSpinWait();
        }
        worker.interrupt();
    }

    private GeminiAnalyzer analyzerFor(String baseUrl, Duration timeout) throws IOException {

        JsonMapper jsonMapper = new JsonMapper();
        GeminiProperties properties = new GeminiProperties("test-key", baseUrl, "gemini-test",
            "low", "v1", directory, timeout);
        return new GeminiAnalyzer(new GeminiClient(properties),
            new AnalysisPrompt(properties, jsonMapper), new GeminiErrorClassifier(), jsonMapper,
            properties);
    }
}
