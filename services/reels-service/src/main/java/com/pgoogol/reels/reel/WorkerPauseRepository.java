package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.WorkerStep;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkerPauseRepository extends JpaRepository<WorkerPause, WorkerStep> {

    boolean existsByWorkerAndPausedUntilAfter(WorkerStep worker, Instant now);
}
