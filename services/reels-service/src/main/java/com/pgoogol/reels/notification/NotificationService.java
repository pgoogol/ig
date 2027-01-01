package com.pgoogol.reels.notification;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.notification.Notification;
import com.pgoogol.reels.domain.notification.Notification.NoteReady;
import com.pgoogol.reels.domain.notification.Notification.ReelDelayed;
import com.pgoogol.reels.domain.notification.Notification.ReelFailed;
import com.pgoogol.reels.domain.notification.Notification.StepPaused;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelAnalysis;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Wie, o czym czat jeszcze nie słyszał. Stan leży w bazie, więc restart niczego nie gubi. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    /** Krótsze czekanie na następną próbę nikomu nie przeszkadza. */
    private static final Duration LONG_WAIT = Duration.ofHours(2);

    private final ReelRepository reelRepository;
    private final WorkerPauseRepository workerPauseRepository;
    private final Clock clock;

    /** Alarm wyprzedza rolki, bo tłumaczy, dlaczego pozostałe nie przychodzą. */
    @Transactional(readOnly = true)
    public Optional<Notification> findNext() {

        Instant now = clock.instant();
        Optional<Notification> alarm =
            workerPauseRepository.findFirstByNotifiedFalseAndPausedUntilAfter(now)
                .map(pause -> new StepPaused(pause.getWorker(), pause.getReason()));
        return alarm.or(this::findNextReel).or(() -> findNextDelay(now));
    }

    private Optional<Notification> findNextReel() {

        return reelRepository.findNextToNotify().map(NotificationService::describe);
    }

    private Optional<Notification> findNextDelay(Instant now) {

        Instant later = now.plus(LONG_WAIT);
        return reelRepository.findNextDelayed(later).map(NotificationService::describeDelay);
    }

    private static Notification describeDelay(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        return new ReelDelayed(shortcode, reel.getLastError());
    }

    private static Notification describe(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        boolean failed = Objects.equals(reel.getStatus(), ReelStatus.FAILED);
        if (failed) {

            return new ReelFailed(shortcode, reel.getLastError());
        }
        ReelAnalysis analysis = reel.getAnalysis();
        return new NoteReady(shortcode, analysis.getResult());
    }

    @Transactional
    public void markNotified(Notification notification) {

        switch (notification) {

            case NoteReady(Shortcode shortcode, _) ->
                reelRepository.markNotified(shortcode.value());
            case ReelFailed(Shortcode shortcode, _) ->
                reelRepository.markNotified(shortcode.value());
            case ReelDelayed(Shortcode shortcode, _) ->
                reelRepository.markDelayNotified(shortcode.value());
            case StepPaused(WorkerStep step, String reason) ->
                workerPauseRepository.markNotified(step, reason);
        }
    }
}
