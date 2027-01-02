package com.pgoogol.reels.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
class ReelQueueTest {

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("wzięta rolka zmienia stan")
    void claimNext_whenReelWaits_marksItAsWorking() {

        // given
        reel("waiting1").insert(jdbcClient);

        // when
        Optional<Reel> claimed = reelQueue.claimNext(WorkerStep.DOWNLOAD);

        // then
        assertThat(claimed).map(Reel::getShortcode).contains("waiting1");
        assertThat(storedStatus("waiting1")).isEqualTo(ReelStatus.DOWNLOADING);
    }

    @Test
    @DisplayName("pusta kolejka nie jest błędem")
    void claimNext_whenNothingWaits_returnsEmpty() {

        // given
        reel("analyzed1").status(ReelStatus.ANALYZED).insert(jdbcClient);
        reel("failed1").status(ReelStatus.FAILED).insert(jdbcClient);

        // when / then
        assertThat(reelQueue.claimNext(WorkerStep.DOWNLOAD)).isEmpty();
    }

    @Test
    @DisplayName("każdy krok bierze tylko rolki ze swojego stanu")
    void claimNext_forAnalysis_takesDownloadedReel() {

        // given
        reel("new-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel("downloaded1").status(ReelStatus.DOWNLOADED).insert(jdbcClient);

        // when
        Optional<Reel> claimed = reelQueue.claimNext(WorkerStep.ANALYSIS);

        // then
        assertThat(claimed).map(Reel::getShortcode).contains("downloaded1");
        assertThat(storedStatus("downloaded1")).isEqualTo(ReelStatus.ANALYZING);
    }

    @Test
    @DisplayName("import czeka na koniec, reszta idzie od najstarszej")
    void claimNext_whenBacklogIsOlder_takesOtherSourcesFirst() {

        // given
        reel("import-old").source(ReelSource.META_EXPORT).age(Duration.ofDays(2)).insert(jdbcClient);
        reel("bot-newer").age(Duration.ofMinutes(1)).insert(jdbcClient);
        reel("chrome-older").source(ReelSource.CHROME_EXT).age(Duration.ofMinutes(5))
            .insert(jdbcClient);

        // when
        List<String> order = Stream.generate(() -> reelQueue.claimNext(WorkerStep.DOWNLOAD))
            .takeWhile(Optional::isPresent)
            .flatMap(Optional::stream)
            .map(Reel::getShortcode)
            .toList();

        // then
        assertThat(order).containsExactly("chrome-older", "bot-newer", "import-old");
    }

    @Test
    @DisplayName("rolka odłożona na później czeka na swoją porę")
    void claimNext_whenRetryIsInFuture_skipsReel() {

        // given
        Instant later = minutesFromNow(5);
        Instant earlier = minutesFromNow(-5);
        reel("later-reel").nextAttemptAt(later).age(Duration.ofHours(1)).insert(jdbcClient);
        reel("due-reel").nextAttemptAt(earlier).insert(jdbcClient);

        // when
        Optional<Reel> first = reelQueue.claimNext(WorkerStep.DOWNLOAD);
        Optional<Reel> second = reelQueue.claimNext(WorkerStep.DOWNLOAD);

        // then
        assertThat(first).map(Reel::getShortcode).contains("due-reel");
        assertThat(second).isEmpty();
    }

    @Test
    @DisplayName("przerwa zatrzymuje tylko swojego workera")
    void claimNext_whenWorkerIsPaused_returnsEmptyOnlyForThatWorker() {

        // given
        reel("new-reel").insert(jdbcClient);
        reel("downloaded1").status(ReelStatus.DOWNLOADED).insert(jdbcClient);
        pause(WorkerStep.DOWNLOAD, minutesFromNow(30));

        // when / then
        assertAll(
            () -> assertThat(reelQueue.claimNext(WorkerStep.DOWNLOAD)).isEmpty(),
            () -> assertThat(reelQueue.claimNext(WorkerStep.ANALYSIS)).isPresent());
    }

    @Test
    @DisplayName("po wyczerpaniu dobowego limitu import czeka, a reszta idzie dalej")
    void claimNext_whenDailyImportLimitIsReached_skipsBacklog() {

        // given
        Instant today = minutesFromNow(-60);
        Instant yesterday = minutesFromNow(-25 * 60);
        started("import-1", today);
        started("import-old", yesterday);
        reel("import-2").source(ReelSource.META_EXPORT).age(Duration.ofHours(2)).insert(jdbcClient);
        reel("import-3").source(ReelSource.META_EXPORT).age(Duration.ofHours(1)).insert(jdbcClient);

        // when
        Optional<Reel> withinLimit = reelQueue.claimNext(WorkerStep.DOWNLOAD);
        Optional<Reel> overLimit = reelQueue.claimNext(WorkerStep.DOWNLOAD);
        reel("bot-reel").insert(jdbcClient);
        Optional<Reel> fromBot = reelQueue.claimNext(WorkerStep.DOWNLOAD);

        // then
        assertThat(withinLimit).map(Reel::getShortcode).contains("import-2");
        assertThat(overLimit).isEmpty();
        assertThat(fromBot).map(Reel::getShortcode).contains("bot-reel");
    }

    @Test
    @DisplayName("miniona przerwa już nie zatrzymuje")
    void claimNext_whenPauseHasEnded_returnsReel() {

        // given
        reel("new-reel").insert(jdbcClient);
        pause(WorkerStep.DOWNLOAD, minutesFromNow(-1));

        // when / then
        assertThat(reelQueue.claimNext(WorkerStep.DOWNLOAD)).isPresent();
    }

    @Test
    @DisplayName("rolka zablokowana przez inną transakcję jest pomijana bez czekania")
    void claimNext_whenFirstReelIsLocked_takesNextOne() throws Exception {

        // given
        reel("locked-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel("free-reel").insert(jdbcClient);

        // when
        Optional<Reel> claimed;
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {

            claimed = transactionTemplate.execute(status -> {

                reelRepository.lockByShortcode("locked-reel").orElseThrow();
                return claimInAnotherTransaction(executor);
            });
        }

        // then
        assertThat(claimed).map(Reel::getShortcode).contains("free-reel");
    }

    @Test
    @DisplayName("przerwany krok to nieudana próba, więc rolka nie wraca do niego bez końca")
    void claimNext_whenPreviousReelWasInterrupted_countsFailedAttempt() {

        // given
        reel("interrupted1").status(ReelStatus.DOWNLOADING).attempts(2).insert(jdbcClient);
        reel("last-chance").status(ReelStatus.DOWNLOADING).attempts(3).insert(jdbcClient);
        reel("other-step").status(ReelStatus.ANALYZING).insert(jdbcClient);

        // when
        Optional<Reel> claimed = reelQueue.claimNext(WorkerStep.DOWNLOAD);

        // then
        Reel interrupted = stored("interrupted1");
        assertAll(
            () -> assertThat(claimed).isEmpty(),
            () -> assertThat(interrupted.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(interrupted.getAttempts()).isEqualTo(3),
            () -> assertThat(interrupted.getNextAttemptAt()).isNotNull(),
            () -> assertThat(interrupted.getLastError()).contains("przerwana"),
            () -> assertThat(storedStatus("last-chance")).isEqualTo(ReelStatus.FAILED),
            () -> assertThat(storedStatus("other-step")).isEqualTo(ReelStatus.ANALYZING));
    }

    private Optional<Reel> claimInAnotherTransaction(ExecutorService executor) {

        Future<Optional<Reel>> future =
            executor.submit(() -> reelQueue.claimNext(WorkerStep.DOWNLOAD));
        try {

            return future.get(5, TimeUnit.SECONDS);
        } catch (Exception ex) {

            throw new IllegalStateException("claimNext czekał na cudzą blokadę", ex);
        }
    }

    private void started(String shortcode, Instant startedAt) {

        reel(shortcode).source(ReelSource.META_EXPORT).status(ReelStatus.DOWNLOADED)
            .downloadStartedAt(startedAt).insert(jdbcClient);
    }

    private void pause(WorkerStep step, Instant until) {

        WorkerPause pause = new WorkerPause(step, until, "test");
        workerPauseRepository.saveAndFlush(pause);
    }

    private static Instant minutesFromNow(long minutes) {

        Instant now = Instant.now();
        return now.plus(Duration.ofMinutes(minutes));
    }

    private Reel stored(String shortcode) {

        return reelRepository.findByShortcode(shortcode).orElseThrow();
    }

    private ReelStatus storedStatus(String shortcode) {

        Reel reel = stored(shortcode);
        return reel.getStatus();
    }
}
