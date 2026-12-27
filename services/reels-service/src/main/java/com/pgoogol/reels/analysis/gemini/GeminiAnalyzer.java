package com.pgoogol.reels.analysis.gemini;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.port.ContentAnalyzer;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class GeminiAnalyzer implements ContentAnalyzer {

    private final GeminiClient geminiClient;
    private final AnalysisPrompt prompt;
    private final GeminiErrorClassifier errorClassifier;
    private final JsonMapper jsonMapper;
    private final GeminiProperties properties;

    @Override
    public AnalysisOutcome analyze(AnalysisRequest request) {

        try {

            return askGemini(request);
        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();
            throw shuttingDown(ex);
        } catch (RuntimeException ex) {

            // SDK zamienia przerwane zapytanie na zwykły błąd sieci
            if (Thread.currentThread().isInterrupted()) {

                throw shuttingDown(ex);
            }
            log.warn("Gemini nie przeanalizowało {}: {}", request.videoFile(), ex.getMessage());
            log.debug("Ślad błędu", ex);
            return errorClassifier.classify(ex);
        }
    }

    private static IllegalStateException shuttingDown(Exception cause) {

        return new IllegalStateException("Aplikacja się zamyka, analiza przerwana", cause);
    }

    private AnalysisOutcome askGemini(AnalysisRequest request) throws InterruptedException {

        Path directory = properties.directory();
        Path video = directory.resolve(request.videoFile());
        String context = prompt.describe(request);
        Map<String, Object> schema = prompt.schemaFor(request.contentTypes());
        Optional<String> answer =
            geminiClient.ask(video, prompt.instruction(), context, schema);
        if (answer.isEmpty()) {

            return new Transient("Gemini nie dało odpowiedzi");
        }
        AnalysisResult result = jsonMapper.readValue(answer.get(), AnalysisResult.class);
        if (!request.allows(result.type())) {

            return new Transient("Gemini wybrało typ spoza słownika: " + result.type());
        }
        return new Analyzed(result, properties.model(), properties.promptVersion());
    }
}
