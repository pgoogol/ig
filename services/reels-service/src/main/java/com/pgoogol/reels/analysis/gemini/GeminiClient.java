package com.pgoogol.reels.analysis.gemini;

import com.google.genai.Client;
import com.google.genai.gaos.models.interactions.Content;
import com.google.genai.gaos.models.interactions.CreateModelInteraction;
import com.google.genai.gaos.models.interactions.CreateModelInteractionResponseFormat;
import com.google.genai.gaos.models.interactions.GenerationConfig;
import com.google.genai.gaos.models.interactions.Interaction;
import com.google.genai.gaos.models.interactions.InteractionsInput;
import com.google.genai.gaos.models.interactions.MediaResolution;
import com.google.genai.gaos.models.interactions.Model;
import com.google.genai.gaos.models.interactions.ResponseFormat;
import com.google.genai.gaos.models.interactions.TextContent;
import com.google.genai.gaos.models.interactions.TextResponseFormat;
import com.google.genai.gaos.models.interactions.TextResponseFormatMimeType;
import com.google.genai.gaos.models.interactions.ThinkingLevel;
import com.google.genai.gaos.models.interactions.VideoContent;
import com.google.genai.gaos.models.interactions.VideoContentMimeType;
import com.google.genai.gaos.models.operations.CreateInteractionRequestBody;
import com.google.genai.gaos.models.operations.CreateInteractionResponse;
import com.google.genai.types.File;
import com.google.genai.types.FileState;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.google.genai.types.UploadFileConfig;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Jedno pytanie o jeden film. Błędy wychodzą jako wyjątki SDK. */
@Slf4j
@Component
public class GeminiClient {

    private static final Duration CHECK_INTERVAL = Duration.ofSeconds(1);

    private static final int MAX_CHECKS = 120;

    private static final UploadFileConfig VIDEO =
        UploadFileConfig.builder().mimeType("video/mp4").build();

    private final Client client;
    private final GeminiProperties properties;

    public GeminiClient(GeminiProperties properties) {

        this.properties = properties;
        if (properties.apiKey().isBlank()) {

            log.warn("Brak GEMINI_API_KEY: pobrane rolki czekają na analizę");
        }
        // ponawia kolejka, a SDK z domyślnymi ustawieniami zużyłoby pięć zapytań na jedną próbę
        HttpRetryOptions singleAttempt = HttpRetryOptions.builder().attempts(1).build();
        Duration timeout = properties.timeout();
        HttpOptions httpOptions = HttpOptions.builder()
            .baseUrl(properties.baseUrl())
            .timeout(Math.toIntExact(timeout.toMillis()))
            .retryOptions(singleAttempt)
            .build();
        client = Client.builder().apiKey(properties.apiKey()).httpOptions(httpOptions).build();
    }

    /**
     * Po odpowiedzi, a także po błędzie, film znika z serwerów Google.
     *
     * @return odpowiedź modelu albo pusto, gdy skończył bez niej
     */
    public Optional<String> ask(Path video, String instruction, String context,
                                Map<String, Object> schema) throws InterruptedException {

        File uploaded = client.files.upload(video.toFile(), VIDEO);
        String name = uploaded.name().orElseThrow();
        try {

            File ready = waitUntilProcessed(uploaded, name);
            String uri = ready.uri().orElseThrow();
            CreateModelInteraction question = question(uri, instruction, context, schema);
            CreateInteractionRequestBody body = CreateInteractionRequestBody.of(question);
            CreateInteractionResponse response = client.interactions.create(body);
            return response.interaction().flatMap(Interaction::outputText);
        } finally {

            delete(name);
        }
    }

    /** Film, którego Gemini nie przetworzy na czas, odrzuci dopiero samo pytanie. */
    private File waitUntilProcessed(File uploaded, String name) throws InterruptedException {

        File current = uploaded;
        int checksLeft = MAX_CHECKS;
        while (isProcessing(current) && checksLeft > 0) {

            Thread.sleep(CHECK_INTERVAL);
            current = client.files.get(name, null);
            checksLeft--;
        }
        return current;
    }

    private static boolean isProcessing(File file) {

        return file.state()
            .map(FileState::knownEnum)
            .filter(FileState.Known.PROCESSING::equals)
            .isPresent();
    }

    private CreateModelInteraction question(String videoUri, String instruction, String context,
                                            Map<String, Object> schema) {

        // wyższa rozdzielczość, bo ilości, ceny i nazwy często stoją tylko w napisach na ekranie
        Content video = VideoContent.builder()
            .uri(videoUri)
            .mimeType(VideoContentMimeType.VIDEO_MP4)
            .resolution(MediaResolution.HIGH)
            .build();
        Content text = TextContent.builder().text(context).build();
        TextResponseFormat json = TextResponseFormat.builder()
            .mimeType(TextResponseFormatMimeType.APPLICATION_JSON)
            .schema(schema)
            .build();
        ResponseFormat format = ResponseFormat.of(json);
        ThinkingLevel thinkingLevel = ThinkingLevel.of(properties.thinkingLevel());
        GenerationConfig config = GenerationConfig.builder().thinkingLevel(thinkingLevel).build();
        return CreateModelInteraction.builder()
            .model(Model.of(properties.model()))
            .systemInstruction(instruction)
            .input(InteractionsInput.ofContent(List.of(video, text)))
            .responseFormat(CreateModelInteractionResponseFormat.of(format))
            .generationConfig(config)
            .store(false)
            .build();
    }

    private void delete(String name) {

        try {

            client.files.delete(name, null);
        } catch (RuntimeException ex) {

            log.warn("Film {} został na serwerach Google, zniknie po 48 godzinach: {}", name,
                ex.getMessage());
        }
    }
}
