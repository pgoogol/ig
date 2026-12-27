package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.ServiceUnavailable;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.retry.RetryPolicy;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Zapisuje wynik analizy i decyduje, czy próbować dalej. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnalysisOutcomeService {

    /**
     * Odmowy też zużywają dzienny limit, więc prób jest niewiele. Ostatnia czeka dobę,
     * bo przeciążenie darmowego Gemini potrafi trwać godzinami.
     */
    private static final RetryPolicy RETRIES = RetryPolicy.of(Duration.ofMinutes(1),
        Duration.ofMinutes(10), Duration.ofHours(1), Duration.ofDays(1));

    private final ReelRepository reelRepository;
    private final ReelQueue reelQueue;
    private final Clock clock;

    @Transactional
    public void save(Shortcode shortcode, AnalysisOutcome outcome) {

        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        Instant now = clock.instant();
        switch (outcome) {

            case Analyzed analyzed -> reel.completeAnalysis(analyzed, now);
            case Transient(String reason) ->
                reelQueue.retryLater(reel, WorkerStep.ANALYSIS, RETRIES, reason);
            case ServiceUnavailable(String reason) -> {

                reel.returnToQueue(WorkerStep.ANALYSIS, reason, now);
                reelQueue.pause(WorkerStep.ANALYSIS, reason);
            }
        }
        log.info("Rolka {}: stan {}, nieudane próby: {}", shortcode.value(), reel.getStatus(),
            reel.getAttempts());
    }
}
