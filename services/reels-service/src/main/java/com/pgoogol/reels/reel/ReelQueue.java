package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kolejka na tabeli {@code reel}. Transakcja obejmuje tylko zmianę stanu, a praca
 * nad rolką dzieje się już poza nią: połączenie z bazą nie czeka na Instagram.
 */
@Component
@RequiredArgsConstructor
public class ReelQueue {

    private final ReelRepository reelRepository;
    private final WorkerPauseRepository workerPauseRepository;
    private final QueueProperties properties;
    private final Clock clock;

    /** Dwa wywołania naraz nie dostaną tej samej rolki. */
    @Transactional
    public Optional<Reel> claimNext(WorkerStep step) {

        Instant now = clock.instant();
        boolean paused = workerPauseRepository.existsByWorkerAndPausedUntilAfter(step, now);
        if (paused) {

            return Optional.empty();
        }
        ReelStatus waiting = step.waiting();
        Optional<Reel> next = reelRepository.lockNextWaiting(waiting.name(), now);
        next.ifPresent(reel -> reel.claim(step, now));
        return next;
    }

    /**
     * Oddaje rolki porzucone w trakcie kroku, np. po restarcie. Liczba prób się nie
     * zmienia, bo to nie rolka zawiniła.
     *
     * @return ile rolek wróciło do kolejki
     */
    @Transactional
    public int releaseStuck(WorkerStep step) {

        Instant now = clock.instant();
        Instant claimedBefore = now.minus(properties.stuckAfter());
        return reelRepository.releaseClaimedBefore(step.working(), step.waiting(), claimedBefore,
            now);
    }
}
