package com.pgoogol.reels.analysis;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.ServiceUnavailable;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.ContentAnalyzer;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Cała droga rolki przez analizę. Gemini udaje mock portu z {@link IntegrationTest}. */
@IntegrationTest
class AnalysisWorkerTest {

    @Autowired
    private AnalysisWorker analysisWorker;

    @Autowired
    private ContentAnalyzer contentAnalyzer;

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("rolka, której jeszcze nie pobrano, nie trafia do Gemini")
    void analyzeNext_whenNothingIsDownloaded_doesNothing() {

        // given
        reel("not-downloaded").insert(jdbcClient);

        // when
        analysisWorker.analyzeNext();

        // then
        verifyNoInteractions(contentAnalyzer);
    }

    @Test
    @DisplayName("Gemini dostaje plik, opis, kolekcję i typy wcześniejszych rolek, każdy raz")
    void analyzeNext_whenReelIsDownloaded_analyzesOldest() {

        // given
        reel("workout").status(ReelStatus.ANALYZED).contentType("Trening").insert(jdbcClient);
        reel("recipe").status(ReelStatus.ANALYZED).contentType("Przepis").insert(jdbcClient);
        reel("next-recipe").status(ReelStatus.ANALYZED).contentType("Przepis").insert(jdbcClient);
        reel("older-reel").status(ReelStatus.DOWNLOADED).age(Duration.ofHours(1))
            .caption("Opis").collection("Na weekend").insert(jdbcClient);
        reel("newer-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        when(contentAnalyzer.analyze(any())).thenReturn(AnalysisFixtures.note());

        // when
        analysisWorker.analyzeNext();

        // then
        verify(contentAnalyzer).analyze(new AnalysisRequest("older-reel.mp4", Optional.of("Opis"),
            Optional.of("Na weekend"), List.of("Przepis", "Trening")));
        assertThat(statusOf("older-reel")).isEqualTo(ReelStatus.ANALYZED);
        assertThat(statusOf("newer-reel")).isEqualTo(ReelStatus.DOWNLOADED);
    }

    @Test
    @DisplayName("po wyczerpaniu limitu następna rolka już nie pyta Gemini")
    void analyzeNext_whenServiceIsUnavailable_pausesAfterFirstReel() {

        // given
        reel("first-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        reel("second-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        when(contentAnalyzer.analyze(any())).thenReturn(new ServiceUnavailable("limit"));

        // when
        analysisWorker.analyzeNext();
        analysisWorker.analyzeNext();

        // then
        verify(contentAnalyzer).analyze(any());
    }

    @Test
    @DisplayName("przerwa w pobieraniu nie zatrzymuje analizy")
    void analyzeNext_whenDownloadIsPaused_stillWorks() {

        // given
        reel("some-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        reelQueue.pause(WorkerStep.DOWNLOAD, "blokada Instagrama");
        when(contentAnalyzer.analyze(any())).thenReturn(AnalysisFixtures.note());

        // when
        analysisWorker.analyzeNext();

        // then
        assertThat(statusOf("some-reel")).isEqualTo(ReelStatus.ANALYZED);
    }

    @Test
    @DisplayName("notatka, której baza nie przyjmie, zużywa próbę i nie pyta Gemini bez końca")
    void analyzeNext_whenDatabaseRefusesNote_usesAttempt() {

        // given
        reel("some-reel").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        AnalysisResult broken = new AnalysisResult("Przepis", "Sernik", "Piecz w 180 \u0000b0C.",
            List.of(), List.of(), List.of(), 0.9);
        when(contentAnalyzer.analyze(any())).thenReturn(new Analyzed(broken, "gemini-test", "v1"));

        // when
        assertThatThrownBy(() -> analysisWorker.analyzeNext())
            .isInstanceOf(DataIntegrityViolationException.class);
        analysisWorker.analyzeNext();

        // then
        Reel reel = reelRepository.findByShortcode("some-reel").orElseThrow();
        assertThat(reel.getStatus()).isEqualTo(ReelStatus.DOWNLOADED);
        assertThat(reel.getAttempts()).isEqualTo(1);
        verify(contentAnalyzer).analyze(any());
    }

    private ReelStatus statusOf(String shortcode) {

        Reel reel = reelRepository.findByShortcode(shortcode).orElseThrow();
        return reel.getStatus();
    }
}
