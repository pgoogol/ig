package com.pgoogol.reels.domain.download;

import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Failure;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate;
import com.pgoogol.reels.domain.download.FailureReaction.WorkerBreak;
import com.pgoogol.reels.domain.retry.RetryPolicy;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

public class DownloadFailurePolicy {

    private static final RetryPolicy AFTER_GLITCH =
        RetryPolicy.of(Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2));

    private static final RetryPolicy AFTER_SILENCE =
        RetryPolicy.of(Duration.ofMinutes(30), Duration.ofHours(6), Duration.ofHours(24));

    private static final List<Duration> BLOCK_BREAKS =
        List.of(Duration.ofMinutes(30), Duration.ofHours(2), Duration.ofHours(12));

    /** Krótka i stała: po naprawie sieci albo ustawień worker rusza sam. */
    private static final Duration REPAIR_BREAK = Duration.ofMinutes(15);

    private static final int SILENT_REELS_MEANING_BLOCK = 3;

    public FailureReaction react(Failure failure, DownloadHistory history) {

        return switch (failure) {

            case NoVideo ignored -> giveUp();
            case Unavailable ignored -> giveUp();
            case Transient ignored -> afterGlitch(history);
            case EmptyResponse ignored -> afterSilence(history);
            case Blocked ignored -> afterBlock(history);
            case Misconfigured ignored -> afterMisconfiguration(history);
        };
    }

    private static FailureReaction giveUp() {

        return new FailureReaction(new ReelFate.GiveUp(), Optional.empty());
    }

    private static FailureReaction afterGlitch(DownloadHistory history) {

        ReelFate fate = retryOrGiveUp(AFTER_GLITCH, history);
        return new FailureReaction(fate, Optional.empty());
    }

    /**
     * Próba liczy się także przy podejrzeniu blokady. Inaczej usunięta rolka
     * wracałaby na początek kolejki po każdej przerwie i zatrzymywała resztę.
     */
    private static FailureReaction afterSilence(DownloadHistory history) {

        ReelFate fate = retryOrGiveUp(AFTER_SILENCE, history);
        boolean looksLikeBlock = history.silentReels() >= SILENT_REELS_MEANING_BLOCK;
        if (looksLikeBlock) {

            return new FailureReaction(fate, blockBreak(history));
        }
        return new FailureReaction(fate, Optional.empty());
    }

    /**
     * Pierwsza blokada nie obciąża rolki. Powtórzona już tak, bo powodem może być
     * ta jedna rolka, a kolejka musi iść dalej.
     */
    private static FailureReaction afterBlock(DownloadHistory history) {

        boolean firstBlock = history.previousBlocks() == 0;
        if (firstBlock) {

            return new FailureReaction(new ReelFate.ReturnToQueue(), blockBreak(history));
        }
        ReelFate fate = retryOrGiveUp(AFTER_SILENCE, history);
        return new FailureReaction(fate, blockBreak(history));
    }

    private static FailureReaction afterMisconfiguration(DownloadHistory history) {

        WorkerBreak repairBreak = new WorkerBreak(REPAIR_BREAK, history.previousBlocks());
        return new FailureReaction(new ReelFate.ReturnToQueue(), Optional.of(repairBreak));
    }

    private static ReelFate retryOrGiveUp(RetryPolicy policy, DownloadHistory history) {

        Optional<Duration> delay = policy.delayAfter(history.failedAttempts());
        return delay.<ReelFate>map(ReelFate.RetryAfter::new)
            .orElseGet(ReelFate.GiveUp::new);
    }

    private static Optional<WorkerBreak> blockBreak(DownloadHistory history) {

        int longest = BLOCK_BREAKS.size() - 1;
        int index = Math.min(history.previousBlocks(), longest);
        Duration duration = BLOCK_BREAKS.get(index);
        return Optional.of(new WorkerBreak(duration, history.previousBlocks() + 1));
    }
}
