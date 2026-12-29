package com.pgoogol.reels.download;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class DownloadOutcomeServiceTest {

    private static final String CODE = "DehZj9wggt0";

    @Autowired
    private DownloadOutcomeService outcomeService;

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("pobrana rolka ma plik, autora i opis, a liczba prób wraca do zera")
    void save_whenDownloaded_storesVideoDetails() {

        // given
        working(2);

        // when
        save(new Downloaded("DehZj9wggt0.mp4", Optional.of("natgeo"), Optional.of("Wilki 🐺"),
            Duration.ofMillis(41_767)));

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.DOWNLOADED),
            () -> assertThat(stored.getVideoPath()).isEqualTo("DehZj9wggt0.mp4"),
            () -> assertThat(stored.getAuthor()).isEqualTo("natgeo"),
            () -> assertThat(stored.getCaption()).isEqualTo("Wilki 🐺"),
            () -> assertThat(stored.getDurationSeconds()).isEqualTo(41),
            () -> assertThat(stored.getDownloadedAt()).isNotNull(),
            () -> assertThat(stored.getAttempts()).isZero(),
            () -> assertThat(stored.getClaimedAt()).isNull());
    }

    @Test
    @DisplayName("udane pobranie kończy awarię")
    void save_whenDownloaded_endsOutage() {

        // given
        working(0);
        reelQueue.pause(WorkerStep.DOWNLOAD, "blokada");

        // when
        save(new Downloaded("film.mp4", Optional.empty(), Optional.empty(), Duration.ZERO));

        // then
        assertThat(pause()).isEmpty();
    }

    @Test
    @DisplayName("rolka nie do pobrania od razu kończy w FAILED z powodem")
    void save_whenUnavailable_failsReel() {

        // given
        working(0);

        // when
        save(new Unavailable("W tym poście nie ma filmu"));

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.FAILED),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getLastError()).isEqualTo("W tym poście nie ma filmu"));
    }

    @ParameterizedTest(name = "po {0} nieudanych czeka {1}")
    @DisplayName("ponowienia czekają 5 minut, godzinę i dobę")
    @CsvSource({"0, PT5M", "1, PT1H", "2, PT24H"})
    void save_whenTransient_schedulesRetry(int failedBefore, Duration delay) {

        // given
        working(failedBefore);

        // when
        save(new Transient("błąd 502"));

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getAttempts()).isEqualTo(failedBefore + 1),
            () -> assertThat(stored.getLastError()).isEqualTo("błąd 502"),
            () -> assertIsIn(stored.getNextAttemptAt(), delay));
    }

    @Test
    @DisplayName("czwarta nieudana próba jest ostatnia")
    void save_whenAttemptsRunOut_failsReel() {

        // given
        working(3);

        // when
        save(new Transient("błąd 502"));

        // then
        assertThat(stored().getStatus()).isEqualTo(ReelStatus.FAILED);
    }

    @Test
    @DisplayName("jedna usunięta rolka ponawiana trzy razy nie wygląda na blokadę")
    void save_whenSameReelFailsRepeatedly_doesNotPauseWorker() {

        // given
        working(0);

        // when
        save(new Transient("cisza"));
        backToWork();
        save(new Transient("cisza"));
        backToWork();
        save(new Transient("cisza"));

        // then
        assertThat(stored().getAttempts()).isEqualTo(3);
        assertThat(pause()).isEmpty();
    }

    @Test
    @DisplayName("awaria otoczenia zatrzymuje worker na 30 minut i nie zabiera próby")
    void save_whenEnvironmentIsBroken_pausesWithoutUsingAttempt() {

        // given
        working(1);

        // when
        save(new Misconfigured("brak sieci"));

        // then
        Reel stored = stored();
        Instant pausedUntil = pause().map(WorkerPause::getPausedUntil).orElseThrow();
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getNextAttemptAt()).isNull(),
            () -> assertIsIn(pausedUntil, Duration.ofMinutes(30)));
    }

    private void working(int failedBefore) {

        reel(CODE).status(ReelStatus.DOWNLOADING).attempts(failedBefore)
            .downloadStartedAt(Instant.now()).insert(jdbcClient);
    }

    private void backToWork() {

        jdbcClient.sql("update reel set status = 'DOWNLOADING'").update();
    }

    private void save(DownloadResult result) {

        outcomeService.save(new Shortcode(CODE), result);
    }

    private Reel stored() {

        return reelRepository.findByShortcode(CODE).orElseThrow();
    }

    private Optional<WorkerPause> pause() {

        return workerPauseRepository.findById(WorkerStep.DOWNLOAD);
    }

    private static void assertIsIn(Instant actual, Duration delay) {

        Instant expected = Instant.now().plus(delay);
        assertThat(actual).isCloseTo(expected, within(20, ChronoUnit.SECONDS));
    }
}
