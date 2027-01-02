package com.pgoogol.reels.reel;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param dailyImportLimit ile rolek z importu wolno wziąć przez 24 godziny
 */
@ConfigurationProperties(prefix = "reels.queue")
public record QueueProperties(@DefaultValue("15") int dailyImportLimit) {
}
