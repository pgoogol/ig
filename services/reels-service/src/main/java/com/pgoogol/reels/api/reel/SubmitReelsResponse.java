package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.ingest.LinkSubmission;
import java.util.List;
import java.util.Objects;

public record SubmitReelsResponse(int queued, List<SubmitItemResponse> items) {

    public static SubmitReelsResponse of(List<LinkSubmission> submissions) {

        List<SubmitItemResponse> items = submissions.stream().map(SubmitItemResponse::of).toList();
        long queued = items.stream()
            .filter(item -> Objects.equals(item.outcome(), SubmitItemResponse.Outcome.QUEUED))
            .count();
        return new SubmitReelsResponse(Math.toIntExact(queued), items);
    }
}
