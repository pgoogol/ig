package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.ContentAnalyzer;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jedna pobrana rolka naraz: weź z kolejki, zapytaj Gemini, zapisz wynik. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnalysisWorker {

    private final ReelQueue reelQueue;
    private final ReelRepository reelRepository;
    private final ContentAnalyzer contentAnalyzer;
    private final AnalysisOutcomeService outcomeService;

    @Scheduled(fixedDelayString = "${reels.analysis.interval}")
    public void analyzeNext() {

        Optional<Reel> next = reelQueue.claimNext(WorkerStep.ANALYSIS);
        next.ifPresent(this::analyze);
    }

    private void analyze(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        List<String> knownTypes = reelRepository.findContentTypes();
        Optional<String> caption = Optional.ofNullable(reel.getCaption());
        Optional<String> collection = Optional.ofNullable(reel.getCollection());
        AnalysisRequest request =
            new AnalysisRequest(reel.getVideoPath(), caption, collection, knownTypes);
        AnalysisOutcome outcome = contentAnalyzer.analyze(request);
        save(shortcode, outcome);
    }

    /** Notatka, której baza nie przyjmie, zużywa próbę. Inaczej wracałaby do Gemini bez końca. */
    private void save(Shortcode shortcode, AnalysisOutcome outcome) {

        try {

            outcomeService.save(shortcode, outcome);
        } catch (DataIntegrityViolationException ex) {

            log.error("Baza nie przyjęła notatki z {}", shortcode.value(), ex);
            outcomeService.save(shortcode, new Transient("Baza nie przyjęła notatki"));
        }
    }
}
