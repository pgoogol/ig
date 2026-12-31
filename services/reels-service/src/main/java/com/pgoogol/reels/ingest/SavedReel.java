package com.pgoogol.reels.ingest;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

public record SavedReel(
    @NotNull @Size(max = 2048) String url,
    @Nullable @Size(max = 200) String collection) {
}
