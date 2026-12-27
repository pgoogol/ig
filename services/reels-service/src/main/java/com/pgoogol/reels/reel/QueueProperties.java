package com.pgoogol.reels.reel;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param dailyImportLimit ile rolek z importu wolno pobrać przez 24 godziny
 */
@ConfigurationProperties(prefix = "reels.queue")
public record QueueProperties(
    @DefaultValue("10m") Duration stuckAfter,
    @DefaultValue("1m") Duration releaseInterval,
    @DefaultValue("50") int dailyImportLimit) {
}
