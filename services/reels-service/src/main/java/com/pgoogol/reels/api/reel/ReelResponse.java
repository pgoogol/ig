package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.domain.model.ContentType;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ReelResponse(
    String shortcode,
    String url,
    ReelSource source,
    @Nullable String collection,
    ReelStatus status,
    int attempts,
    @Nullable Instant nextAttemptAt,
    @Nullable String lastError,
    @Nullable ContentType contentType,
    @Nullable String author,
    @Nullable String caption,
    @Nullable Integer durationSeconds,
    @Nullable Instant downloadedAt,
    Instant createdAt,
    Instant updatedAt) {
}
