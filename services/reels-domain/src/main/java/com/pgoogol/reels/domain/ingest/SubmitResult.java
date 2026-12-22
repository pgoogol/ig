package com.pgoogol.reels.domain.ingest;

/** Co się stało z wysłanym linkiem. */
public sealed interface SubmitResult {

    /** Rolka czeka na pobranie; {@code position} liczy się od 1. */
    record Queued(long position) implements SubmitResult {
    }

    record InProgress() implements SubmitResult {
    }

    record AlreadyAnalyzed() implements SubmitResult {
    }

    record InvalidLink() implements SubmitResult {
    }
}
