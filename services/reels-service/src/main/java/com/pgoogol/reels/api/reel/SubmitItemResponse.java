package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.ingest.LinkSubmission;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record SubmitItemResponse(
    String url,
    @Nullable String shortcode,
    Outcome outcome,
    @Nullable Long position) {

    public enum Outcome {

        QUEUED,
        IN_PROGRESS,
        ALREADY_ANALYZED,
        INVALID_LINK
    }

    public static SubmitItemResponse of(LinkSubmission submission) {

        String code = Optional.ofNullable(submission.shortcode())
            .map(Shortcode::value)
            .orElse(null);
        String link = submission.link();
        return switch (submission.result()) {

            case SubmitResult.Queued(long position) ->
                new SubmitItemResponse(link, code, Outcome.QUEUED, position);
            case SubmitResult.InProgress ignored ->
                new SubmitItemResponse(link, code, Outcome.IN_PROGRESS, null);
            case SubmitResult.AlreadyAnalyzed ignored ->
                new SubmitItemResponse(link, code, Outcome.ALREADY_ANALYZED, null);
            case SubmitResult.InvalidLink ignored ->
                new SubmitItemResponse(link, code, Outcome.INVALID_LINK, null);
        };
    }
}
