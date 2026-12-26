package com.pgoogol.reels.domain.ingest;

public sealed interface SubmitResult {

    /** {@code position} liczy się od 1. */
    record Queued(long position) implements SubmitResult {
    }

    record InProgress() implements SubmitResult {
    }

    record AlreadyAnalyzed() implements SubmitResult {
    }

    record InvalidLink() implements SubmitResult {
    }
}
