package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.ingest.LinkSubmission;
import java.util.List;

public record SubmitReelsResponse(List<SubmitItemResponse> items) {

    public static SubmitReelsResponse of(List<LinkSubmission> submissions) {

        List<SubmitItemResponse> items = submissions.stream().map(SubmitItemResponse::of).toList();
        return new SubmitReelsResponse(items);
    }
}
