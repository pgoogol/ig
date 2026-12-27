package com.pgoogol.reels.domain.model;

/**
 * Para stanów jest tu, a nie w argumentach kolejki, żeby nie dało się
 * przeskoczyć kroku.
 */
public enum WorkerStep {

    DOWNLOAD("Pobieranie", ReelStatus.NEW, ReelStatus.DOWNLOADING),
    ANALYSIS("Analiza", ReelStatus.DOWNLOADED, ReelStatus.ANALYZING);

    private final String label;
    private final ReelStatus waiting;
    private final ReelStatus working;

    WorkerStep(String label, ReelStatus waiting, ReelStatus working) {

        this.label = label;
        this.waiting = waiting;
        this.working = working;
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
}
