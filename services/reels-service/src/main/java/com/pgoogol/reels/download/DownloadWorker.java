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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Co minutę jedna rolka: weź z kolejki, pobierz, zapisz wynik. */
@Slf4j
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
        DownloadResult result = videoDownloader.download(shortcode);
        save(shortcode, result);
    }

    /** Opis, którego baza nie przyjmie, zużywa próbę. Inaczej rolka pobierałaby się bez końca. */
    private void save(Shortcode shortcode, DownloadResult result) {

        try {

            outcomeService.save(shortcode, result);
        } catch (DataIntegrityViolationException ex) {

            log.error("Baza nie przyjęła opisu rolki {}", shortcode.value(), ex);
            outcomeService.save(shortcode, new Transient("Baza nie przyjęła opisu rolki"));
        }
    }
}
