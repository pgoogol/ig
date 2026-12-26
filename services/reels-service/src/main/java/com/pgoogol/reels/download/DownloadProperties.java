package com.pgoogol.reels.download;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param minGap    najkrótszy odstęp między rolkami
 * @param maxJitter losowy dodatek do odstępu, żeby ruch nie był równy jak zegar
 */
@ConfigurationProperties(prefix = "reels.download")
public record DownloadProperties(
    @DefaultValue("60s") Duration minGap,
    @DefaultValue("60s") Duration maxJitter) {
}
