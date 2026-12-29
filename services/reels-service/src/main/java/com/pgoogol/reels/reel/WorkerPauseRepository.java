package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.WorkerStep;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WorkerPauseRepository extends JpaRepository<WorkerPause, WorkerStep> {

    boolean existsByWorkerAndPausedUntilAfter(WorkerStep worker, Instant now);

    List<WorkerPause> findByPausedUntilAfter(Instant now);

    Optional<WorkerPause> findFirstByNotifiedFalseAndPausedUntilAfter(Instant now);

    @Modifying
    @Query("""
        update WorkerPause p
        set p.notified = true
        where p.worker = :worker and p.reason = :reason
        """)
    void markNotified(WorkerStep worker, String reason);
}
