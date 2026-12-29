package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ReelSummaryResponse(
    String shortcode,
    String url,
    ReelSource source,
    @Nullable String collection,
    ReelStatus status,
    @Nullable String lastError,
    @Nullable Instant nextAttemptAt,
    @Nullable String contentType,
    @Nullable String title,
    @Nullable String summary,
    @Nullable String author,
    Instant createdAt) {
}
