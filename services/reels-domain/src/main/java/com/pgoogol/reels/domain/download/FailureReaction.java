package com.pgoogol.reels.domain.download;

import java.time.Duration;
import java.util.Optional;

/** Co zrobić z rolką i czy zatrzymać cały worker. */
public record FailureReaction(ReelFate fate, Optional<WorkerBreak> workerBreak) {

    public sealed interface ReelFate {

        record GiveUp() implements ReelFate {
        }

        record RetryAfter(Duration delay) implements ReelFate {
        }

        /** Próba się nie liczy, bo to nie rolka zawiniła. */
        record ReturnToQueue() implements ReelFate {
        }
    }

    /**
     * @param blocksInRow licznik do zapamiętania; od niego zależy długość kolejnej przerwy
     */
    public record WorkerBreak(Duration duration, int blocksInRow) {
    }
}
