package com.pgoogol.reels.api.reel;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record SubmitReelsRequest(
    @NotEmpty @Size(max = 200) List<@NotNull @Size(max = 2048) String> urls,
    @Nullable SubmitSource source,
    @Nullable @Size(max = 200) String collection) {

    public SubmitReelsRequest {

        source = Objects.requireNonNullElse(source, SubmitSource.API);
    }
}
