package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.retry.RetryPolicy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Kolejka na tabeli {@code reel}. Transakcja obejmuje tylko zmianę stanu, a praca
 * nad rolką dzieje się już poza nią: połączenie z bazą nie czeka na Instagram.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReelQueue {

    private static final Duration PAUSE = Duration.ofMinutes(30);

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
        boolean withBacklog = isBacklogAllowed(step, now);
        Optional<Reel> next = reelRepository.lockNextWaiting(waiting.name(), withBacklog, now);
        next.ifPresent(reel -> reel.claim(step, now));
        return next;
    }

    /** Rolka to jedno pobranie i jedna analiza, więc limit wystarczy sprawdzić na początku. */
    private boolean isBacklogAllowed(WorkerStep step, Instant now) {

        boolean usesInstagram = Objects.equals(step, WorkerStep.DOWNLOAD);
        if (!usesInstagram) {

            return true;
        }
        Instant dayAgo = now.minus(Duration.ofDays(1));
        long started = reelRepository.countBySourceAndDownloadStartedAtAfter(
            ReelSource.META_EXPORT, dayAgo);
        return started < properties.dailyImportLimit();
    }

    /** Nieudana próba. Po ostatniej rolka zostaje w FAILED. */
    @Transactional
    public void retryLater(Reel reel, WorkerStep step, RetryPolicy retries, String reason) {

        Instant now = clock.instant();
        int failedAttempts = reel.getAttempts() + 1;
        Optional<Duration> delay = retries.delayAfter(failedAttempts);
        if (delay.isEmpty()) {

            reel.fail(reason, now);
            return;
        }
        Instant attemptAt = now.plus(delay.get());
        reel.retryLater(step, reason, attemptAt, now);
    }

    /** Zatrzymuje cały krok, bo następna rolka skończyłaby tak samo. */
    @Transactional
    public void pause(WorkerStep step, String reason) {

        Instant now = clock.instant();
        Instant until = now.plus(PAUSE);
        WorkerPause pause = workerPauseRepository.findById(step)
            .orElseGet(() -> new WorkerPause(step, until, reason));
        pause.renew(until, reason);
        workerPauseRepository.save(pause);
        log.warn("Krok {} wstrzymany do {}: {}", step, until, reason);
    }

    /** Udany krok kończy awarię, więc następna przerwa będzie już nową i obudzi alarm. */
    @Transactional
    public void endOutage(WorkerStep step) {

        workerPauseRepository.deleteById(step);
    }

    @Transactional(readOnly = true)
    public QueueStatus getStatus() {

        Instant now = clock.instant();
        Instant dayAgo = now.minus(Duration.ofDays(1));
        long toDownload = countReels(WorkerStep.DOWNLOAD);
        long toAnalyze = countReels(WorkerStep.ANALYSIS);
        long downloadedLastDay = reelRepository.countByDownloadedAtAfter(dayAgo);
        List<WorkerPause> pauses = workerPauseRepository.findByPausedUntilAfter(now);
        return new QueueStatus(toDownload, toAnalyze, downloadedLastDay,
            properties.dailyImportLimit(), pauses);
    }

    /** Razem z rolką, nad którą krok właśnie pracuje. */
    private long countReels(WorkerStep step) {

        List<ReelStatus> statuses = List.of(step.waiting(), step.working());
        return reelRepository.countByStatusIn(statuses);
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
