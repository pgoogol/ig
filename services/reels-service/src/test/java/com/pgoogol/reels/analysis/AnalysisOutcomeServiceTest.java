package com.pgoogol.reels.analysis;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.ServiceUnavailable;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Transient;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelAnalysis;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class AnalysisOutcomeServiceTest {

    private static final String CODE = "DehZj9wggt0";

    @Autowired
    private AnalysisOutcomeService outcomeService;

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("notatka wraca z bazy taka sama, razem z modelem i wersją promptu")
    void save_whenAnalyzed_storesNote() {

        // given
        working(2);
        Analyzed note = AnalysisFixtures.note();

        // when
        save(note);

        // then
        Reel stored = stored();
        ReelAnalysis analysis = stored.getAnalysis();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.ANALYZED),
            () -> assertThat(stored.getAttempts()).isZero(),
            () -> assertThat(stored.getClaimedAt()).isNull(),
            () -> assertThat(analysis.getResult()).isEqualTo(note.result()),
            () -> assertThat(analysis.getContentType()).isEqualTo("Trening"),
            () -> assertThat(analysis.getModel()).isEqualTo("gemini-test"),
            () -> assertThat(analysis.getPromptVersion()).isEqualTo("v1"));
    }

    @Test
    @DisplayName("udana analiza kończy awarię")
    void save_whenAnalyzed_endsOutage() {

        // given
        working(0);
        reelQueue.pause(WorkerStep.ANALYSIS, "limit");
        reelQueue.pause(WorkerStep.DOWNLOAD, "blokada");

        // when
        save(AnalysisFixtures.note());

        // then
        assertThat(workerPauseRepository.findAll()).singleElement()
            .extracting(WorkerPause::getWorker)
            .isEqualTo(WorkerStep.DOWNLOAD);
    }

    @Test
    @DisplayName("notatka leży w bazie jako zwykły JSON, więc da się w niej szukać")
    void save_whenAnalyzed_storesPlainJson() {

        // given
        working(0);

        // when
        save(AnalysisFixtures.note());

        // then
        String exercise = jdbcClient
            .sql("select result -> 'sections' -> 0 -> 'items' ->> 1 from reel")
            .query(String.class)
            .single();
        assertThat(exercise).isEqualTo("Żabki: 30 sekund");
    }

    @ParameterizedTest(name = "po {0} nieudanych czeka {1}")
    @DisplayName("ponowienia czekają minutę, 10 minut i godzinę, a film zostaje na dysku")
    @CsvSource({"0, PT1M", "1, PT10M", "2, PT1H"})
    void save_whenTransient_schedulesRetry(int failedBefore, Duration delay) {

        // given
        working(failedBefore);

        // when
        save(new Transient("błąd 500"));

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.DOWNLOADED),
            () -> assertThat(stored.getAttempts()).isEqualTo(failedBefore + 1),
            () -> assertThat(stored.getLastError()).isEqualTo("błąd 500"),
            () -> assertIsIn(stored.getNextAttemptAt(), delay));
    }

    @Test
    @DisplayName("czwarta nieudana próba jest ostatnia")
    void save_whenAttemptsRunOut_failsReel() {

        // given
        working(3);

        // when
        save(new Transient("błąd 500"));

        // then
        assertThat(stored().getStatus()).isEqualTo(ReelStatus.FAILED);
    }

    @Test
    @DisplayName("dzienny limit zatrzymuje analizę na 30 minut i nie zabiera próby")
    void save_whenServiceIsUnavailable_pausesWithoutUsingAttempt() {

        // given
        working(1);

        // when
        save(new ServiceUnavailable("Wyczerpany dzienny limit Gemini"));

        // then
        Reel stored = stored();
        WorkerPause pause = workerPauseRepository.findById(WorkerStep.ANALYSIS).orElseThrow();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.DOWNLOADED),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getNextAttemptAt()).isNull(),
            () -> assertIsIn(pause.getPausedUntil(), Duration.ofMinutes(30)));
    }

    private void working(int failedBefore) {

        reel(CODE).status(ReelStatus.ANALYZING).attempts(failedBefore).insert(jdbcClient);
    }

    private void save(AnalysisOutcome outcome) {

        outcomeService.save(new Shortcode(CODE), outcome);
    }

    private Reel stored() {

        return reelRepository.findByShortcode(CODE).orElseThrow();
    }

    private static void assertIsIn(Instant actual, Duration delay) {

        Instant expected = Instant.now().plus(delay);
        assertThat(actual).isCloseTo(expected, within(20, ChronoUnit.SECONDS));
    }
}
