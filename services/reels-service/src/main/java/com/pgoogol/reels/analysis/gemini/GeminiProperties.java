package com.pgoogol.reels.analysis.gemini;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param apiKey        bez klucza pobrane rolki czekają w kolejce
 * @param thinkingLevel im wyższy, tym dokładniej i dłużej model się zastanawia
 * @param promptVersion katalog w {@code llm/reel-analysis}
 * @param directory     biblioteka filmów
 * @param timeout       limit na jedno żądanie; musi być krótszy niż
 *                      {@code reels.queue.stuck-after}
 */
@ConfigurationProperties(prefix = "reels.gemini")
public record GeminiProperties(
    @DefaultValue("") String apiKey,
    @DefaultValue("https://generativelanguage.googleapis.com") String baseUrl,
    @DefaultValue("gemini-helium") String model,
    @DefaultValue("low") String thinkingLevel,
    @DefaultValue("v1") String promptVersion,
    @DefaultValue("/data/reels") Path directory,
    @DefaultValue("5m") Duration timeout) {

    /** Klucz nie może trafić do logów razem z konfiguracją. */
    @Override
    public String toString() {

        return "GeminiProperties[model=%s]".formatted(model);
    }
}
