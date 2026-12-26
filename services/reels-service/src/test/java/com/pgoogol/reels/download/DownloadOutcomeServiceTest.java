package com.pgoogol.reels.download;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class DownloadOutcomeServiceTest {

    private static final String CODE = "DehZj9wggt0";
    private static final DownloadResult DOWNLOADED = new Downloaded(CODE + ".mp4",
        Optional.of("natgeo"), Optional.of("Wilki 🐺"), Duration.ofMillis(41_767));

    @Autowired
    private DownloadOutcomeService outcomeService;

    @Autowired
    private SilentReels silentReels;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void forgetSilentReels() {

        silentReels.clear();
    }

    @Test
    @DisplayName("pobrana rolka ma plik, autora i opis, a liczba prób wraca do zera")
    void save_whenDownloaded_storesVideoDetails() {

        // given
        working(CODE, 2);

        // when
        save(CODE, DOWNLOADED);

        // then
        Reel stored = stored(CODE);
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
    @DisplayName("post bez filmu kończy w FAILED z powodem")
    void save_whenThereIsNoVideo_failsReel() {

        // given
        working(CODE, 0);

        // when
        save(CODE, new NoVideo("W tym poście nie ma filmu"));

        // then
        Reel stored = stored(CODE);
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.FAILED),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getLastError()).isEqualTo("W tym poście nie ma filmu"));
    }

    @Test
    @DisplayName("po chwilowym błędzie rolka czeka 5 minut i pamięta próbę")
    void save_whenFailureIsTransient_schedulesRetry() {

        // given
        working(CODE, 0);

        // when
        save(CODE, new Transient("błąd 502"));

        // then
        Reel stored = stored(CODE);
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getLastError()).isEqualTo("błąd 502"),
            () -> assertIsIn(stored.getNextAttemptAt(), Duration.ofMinutes(5)),
            () -> assertThat(pause()).isEmpty());
    }

    @Test
    @DisplayName("czwarta nieudana próba jest ostatnia")
    void save_whenAttemptsRunOut_failsReel() {

        // given
        working(CODE, 3);

        // when
        save(CODE, new Transient("błąd 502"));

        // then
        assertThat(stored(CODE).getStatus()).isEqualTo(ReelStatus.FAILED);
    }

    @Test
    @DisplayName("kolejne blokady wydłużają przerwę, a pobrana rolka zaczyna liczenie od nowa")
    void save_whenBlockedRepeatedly_makesBreaksLongerUntilSuccess() {

        // given
        List.of("reel-1", "reel-2", "reel-3", "reel-4").forEach(code -> working(code, 0));

        // when / then
        save("reel-1", new Blocked("blokada"));
        assertIsIn(pausedUntil(), Duration.ofMinutes(30));

        save("reel-2", new Blocked("blokada"));
        assertIsIn(pausedUntil(), Duration.ofHours(2));

        save("reel-3", DOWNLOADED);
        assertThat(pause()).isEmpty();

        save("reel-4", new Blocked("blokada"));
        assertIsIn(pausedUntil(), Duration.ofMinutes(30));
    }

    @Test
    @DisplayName("trzy różne rolki bez odpowiedzi z rzędu wyglądają na blokadę")
    void save_whenThirdReelInRowIsSilent_pausesWorker() {

        // given
        List.of("reel-1", "reel-2", "reel-3").forEach(code -> working(code, 0));
        DownloadResult silence = new EmptyResponse("cisza");

        // when
        save("reel-1", silence);
        save("reel-2", silence);
        Optional<WorkerPause> afterTwo = pause();
        save("reel-3", silence);

        // then
        assertThat(afterTwo).isEmpty();
        assertIsIn(pausedUntil(), Duration.ofMinutes(30));
        assertThat(stored("reel-3").getAttempts()).isEqualTo(1);
    }

    @Test
    @DisplayName("jedna usunięta rolka ponawiana trzy razy nie udaje blokady")
    void save_whenSameReelIsSilentRepeatedly_doesNotPauseWorker() {

        // given
        DownloadResult silence = new EmptyResponse("cisza");
        working(CODE, 0);

        // when
        save(CODE, silence);
        backToWork(CODE);
        save(CODE, silence);
        backToWork(CODE);
        save(CODE, silence);

        // then
        assertThat(pause()).isEmpty();
        assertThat(stored(CODE).getAttempts()).isEqualTo(3);
    }

    @Test
    @DisplayName("brak sieci zatrzymuje worker na 15 minut i nie zabiera próby")
    void save_whenEnvironmentIsBroken_pausesWithoutUsingAttempt() {

        // given
        working(CODE, 1);

        // when
        save(CODE, new Misconfigured("brak sieci"));

        // then
        Reel stored = stored(CODE);
        assertAll(
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getAttempts()).isEqualTo(1),
            () -> assertThat(stored.getNextAttemptAt()).isNull(),
            () -> assertIsIn(pausedUntil(), Duration.ofMinutes(15)));
    }

    @Test
    @DisplayName("spóźniony wynik nie nadpisuje rolki, która wróciła już do kolejki")
    void save_whenReelWasReleasedMeanwhile_ignoresResult() {

        // given
        reel(CODE).status(ReelStatus.NEW).insert(jdbcClient);

        // when
        save(CODE, DOWNLOADED);

        // then
        assertThat(stored(CODE).getStatus()).isEqualTo(ReelStatus.NEW);
        assertThat(stored(CODE).getVideoPath()).isNull();
    }

    private void working(String shortcode, int attempts) {

        reel(shortcode).status(ReelStatus.DOWNLOADING).attempts(attempts).insert(jdbcClient);
    }

    private void backToWork(String shortcode) {

        jdbcClient.sql("update reel set status = 'DOWNLOADING' where shortcode = :shortcode")
            .param("shortcode", shortcode)
            .update();
    }

    private void save(String shortcode, DownloadResult result) {

        outcomeService.save(new Shortcode(shortcode), result);
    }

    private Reel stored(String shortcode) {

        return reelRepository.findByShortcode(shortcode).orElseThrow();
    }

    private Optional<WorkerPause> pause() {

        return workerPauseRepository.findById(WorkerStep.DOWNLOAD);
    }

    private Instant pausedUntil() {

        return pause().map(WorkerPause::getPausedUntil).orElseThrow();
    }

    private static void assertIsIn(Instant actual, Duration delay) {

        Instant expected = Instant.now().plus(delay);
        assertThat(actual).isCloseTo(expected, within(20, ChronoUnit.SECONDS));
    }
}
