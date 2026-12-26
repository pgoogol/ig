package com.pgoogol.reels.reel;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "reels.queue")
public record QueueProperties(
    @DefaultValue("10m") Duration stuckAfter,
    @DefaultValue("1m") Duration releaseInterval) {
}
