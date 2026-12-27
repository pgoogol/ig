package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.WorkerStep;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "worker_pause")
public class WorkerPause {

    @Id
    @Enumerated(EnumType.STRING)
    private WorkerStep worker;

    @Column(name = "paused_until", nullable = false)
    private Instant pausedUntil;

    @Column(nullable = false)
    private String reason;

    @Column(nullable = false)
    private boolean notified;

    protected WorkerPause() {

    }

    public WorkerPause(WorkerStep worker, Instant pausedUntil, String reason) {

        this.worker = Objects.requireNonNull(worker, "worker");
        this.pausedUntil = Objects.requireNonNull(pausedUntil, "pausedUntil");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /** Ten sam powód z rzędu to wciąż ta sama awaria, więc czat już o niej wie. */
    void renew(Instant until, String newReason) {

        notified = notified && Objects.equals(reason, newReason);
        pausedUntil = until;
        reason = newReason;
    }

    public boolean isActiveAt(Instant now) {

        return pausedUntil.isAfter(now);
    }

    public WorkerStep getWorker() {

        return worker;
    }

    public Instant getPausedUntil() {

        return pausedUntil;
    }

    public String getReason() {

        return reason;
    }
}
