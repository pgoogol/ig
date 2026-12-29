package com.pgoogol.reels.api.queue;

import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.WorkerPause;
import java.time.Instant;

public record PauseResponse(WorkerStep step, Instant until, String reason) {

    public static PauseResponse of(WorkerPause pause) {

        return new PauseResponse(pause.getWorker(), pause.getPausedUntil(), pause.getReason());
    }
}
