package com.pgoogol.reels.api;

import com.pgoogol.reels.ingest.LinkSubmission;
import java.util.List;
import java.util.Objects;

/**
 * @param queued ile linków trafiło do kolejki
 */
public record SubmitReelsResponse(int queued, List<SubmitItemResponse> items) {

    public static SubmitReelsResponse of(List<LinkSubmission> submissions) {

        List<SubmitItemResponse> items = submissions.stream().map(SubmitItemResponse::of).toList();
        long queued = items.stream()
            .filter(item -> Objects.equals(item.outcome(), SubmitItemResponse.Outcome.QUEUED))
            .count();
        return new SubmitReelsResponse(Math.toIntExact(queued), items);
    }
}
