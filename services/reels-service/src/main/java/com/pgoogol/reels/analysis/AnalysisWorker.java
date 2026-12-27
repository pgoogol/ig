package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.analysis.ContentType;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.ContentAnalyzer;
import com.pgoogol.reels.reel.ContentTypeRepository;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Jedna pobrana rolka naraz: weź z kolejki, zapytaj Gemini, zapisz wynik. */
@Component
@RequiredArgsConstructor
public class AnalysisWorker {

    private final ReelQueue reelQueue;
    private final ContentTypeRepository contentTypeRepository;
    private final ContentAnalyzer contentAnalyzer;
    private final AnalysisOutcomeService outcomeService;

    @Scheduled(fixedDelayString = "${reels.analysis.interval}")
    public void analyzeNext() {

        Optional<Reel> next = reelQueue.claimNext(WorkerStep.ANALYSIS);
        next.ifPresent(this::analyze);
    }

    private void analyze(Reel reel) {

        Shortcode shortcode = new Shortcode(reel.getShortcode());
        List<ContentType> contentTypes = contentTypeRepository.findAll();
        Optional<String> caption = Optional.ofNullable(reel.getCaption());
        Optional<String> collection = Optional.ofNullable(reel.getCollection());
        AnalysisRequest request =
            new AnalysisRequest(reel.getVideoPath(), caption, collection, contentTypes);
        AnalysisOutcome outcome = contentAnalyzer.analyze(request);
        outcomeService.save(shortcode, outcome);
    }
}
