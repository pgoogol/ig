package com.pgoogol.reels.domain.model;

/**
 * Para stanów jest tu, a nie w argumentach kolejki, żeby nie dało się
 * przeskoczyć kroku.
 */
public enum WorkerStep {

    DOWNLOAD(ReelStatus.NEW, ReelStatus.DOWNLOADING),
    ANALYSIS(ReelStatus.DOWNLOADED, ReelStatus.ANALYZING);

    private final ReelStatus waiting;
    private final ReelStatus working;

    WorkerStep(ReelStatus waiting, ReelStatus working) {

        this.waiting = waiting;
        this.working = working;
    }

    public ReelStatus waiting() {

        return waiting;
    }

    public ReelStatus working() {

        return working;
    }
}
