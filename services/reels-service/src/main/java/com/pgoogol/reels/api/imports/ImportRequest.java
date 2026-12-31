package com.pgoogol.reels.api.imports;

import com.pgoogol.reels.ingest.SavedReel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ImportRequest(
    @NotEmpty @Size(max = 10_000) List<@NotNull @Valid SavedReel> reels) {
}
