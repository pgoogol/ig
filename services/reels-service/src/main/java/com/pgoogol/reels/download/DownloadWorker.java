package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.VideoDownloader;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Bierze z kolejki po jednej rolce i oddaje ją pobraną albo z powodem błędu. */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "reels.download.enabled", havingValue = "true",
    matchIfMissing = true)
public class DownloadWorker {

    private final ReelQueue reelQueue;
    private final VideoDownloader videoDownloader;
    private final DownloadOutcomeService outcomeService;
    private final DownloadPacer pacer;

    @Scheduled(fixedDelayString = "${reels.download.poll-interval}",
        scheduler = "downloadScheduler")
    public void downloadNext() {

        if (!pacer.isReady()) {

            return;
        }
        Optional<Reel> claimed = reelQueue.claimNext(WorkerStep.DOWNLOAD);
        claimed.ifPresent(this::download);
    }

    private void download(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        log.info("Pobieram rolkę {}", shortcode.value());
        try {

            DownloadResult result = downloadSafely(shortcode);
            outcomeService.save(shortcode, result);
        } finally {

            pacer.startBreak();
        }
    }

    /** Nieznany wyjątek liczy się jako próba, inaczej ta sama rolka wracałaby bez końca. */
    private DownloadResult downloadSafely(Shortcode shortcode) {

        try {

            return videoDownloader.download(shortcode);
        } catch (RuntimeException ex) {

            // przy zamykaniu aplikacji rolkę odda StuckReelReleaser po restarcie
            boolean shuttingDown = Thread.currentThread().isInterrupted();
            if (shuttingDown) {

                throw ex;
            }
            log.error("Nieoczekiwany błąd przy pobieraniu {}", shortcode.value(), ex);
            return new Transient("Nieoczekiwany błąd: " + ex.getMessage());
        }
    }
}
