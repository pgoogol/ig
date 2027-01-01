package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Filtry listy. Pusty nie zawęża wyniku.
 *
 * @param words słowa z notatki, opisu, autora albo tagów
 */
public record ReelSearch(String words, @Nullable String type, @Nullable String collection,
                         @Nullable List<ReelStatus> statuses, @Nullable ReelSource source,
                         ReelOrder order) {

    public ReelSearch {

        statuses = Objects.requireNonNullElse(statuses, List.of(ReelStatus.values()));
    }
}
