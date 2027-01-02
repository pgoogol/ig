package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.download.DownloadOutcome;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.VideoDownloader;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Co minutę jedna rolka: weź z kolejki, pobierz, zapisz wynik. */
@Component
@RequiredArgsConstructor
public class DownloadWorker {

    private final ReelQueue reelQueue;
    private final VideoDownloader videoDownloader;
    private final DownloadOutcomeService outcomeService;

    @Scheduled(fixedDelayString = "${reels.download.interval}")
    public void downloadNext() {

        Optional<Reel> next = reelQueue.claimNext(WorkerStep.DOWNLOAD);
        next.ifPresent(this::download);
    }

    private void download(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        DownloadOutcome outcome = videoDownloader.download(shortcode);
        outcomeService.save(shortcode, outcome);
    }
}
