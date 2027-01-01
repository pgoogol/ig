package com.pgoogol.reels.domain.model;

import com.pgoogol.reels.domain.retry.RetryPolicy;
import java.time.Duration;

/**
 * Wszystko, czym różnią się kroki. Para stanów jest tu, a nie w argumentach kolejki, żeby nie
 * dało się przeskoczyć kroku.
 */
public enum WorkerStep {

    DOWNLOAD("Pobieranie", ReelStatus.NEW, ReelStatus.DOWNLOADING,
        RetryPolicy.of(Duration.ofMinutes(5), Duration.ofHours(1), Duration.ofDays(1))),

    /** Odmowy też zużywają dzienny limit, więc prób jest niewiele. */
    ANALYSIS("Analiza", ReelStatus.DOWNLOADED, ReelStatus.ANALYZING,
        RetryPolicy.of(Duration.ofMinutes(1), Duration.ofMinutes(10), Duration.ofHours(1)));

    private final String label;
    private final ReelStatus waiting;
    private final ReelStatus working;
    private final RetryPolicy retries;

    WorkerStep(String label, ReelStatus waiting, ReelStatus working, RetryPolicy retries) {

        this.label = label;
        this.waiting = waiting;
        this.working = working;
        this.retries = retries;
    }

    /** Nazwa, którą widzi użytkownik. */
    public String label() {

        return label;
    }

    public ReelStatus waiting() {

        return waiting;
    }

    public ReelStatus working() {

        return working;
    }

    public RetryPolicy retries() {

        return retries;
    }
}
