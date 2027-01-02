package com.pgoogol.reels.ingest;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.ingest.SubmitResult.AlreadyAnalyzed;
import com.pgoogol.reels.domain.ingest.SubmitResult.InProgress;
import com.pgoogol.reels.domain.ingest.SubmitResult.Queued;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class ReelIngestServiceTest {

    private static final String CODE = "DehZj9wggt0";
    private static final Shortcode SHORTCODE = new Shortcode(CODE);
    private static final long CHAT = 42L;

    @Autowired
    private ReelIngestService reelIngestService;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Value("${reels.video-directory}")
    private Path videoDirectory;

    @Test
    @DisplayName("nowa rolka trafia do kolejki z całym opisem pochodzenia")
    void submit_whenReelIsNew_storesItAsNew() {

        // when
        SubmitResult result =
            reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, "Przepisy", CHAT);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new Queued(1)),
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getUrl()).isEqualTo("https://www.instagram.com/reel/DehZj9wggt0/"),
            () -> assertThat(stored.getSource()).isEqualTo(ReelSource.TELEGRAM),
            () -> assertThat(stored.getCollection()).isEqualTo("Przepisy"),
            () -> assertThat(stored.getChatId()).isEqualTo(CHAT));
    }

    @Test
    @DisplayName("kolekcja i czat są opcjonalne")
    void submit_whenOptionalFieldsAreMissing_storesNulls() {

        // when
        reelIngestService.submit(SHORTCODE, ReelSource.API, null, null);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(stored.getCollection()).isNull(),
            () -> assertThat(stored.getChatId()).isNull());
    }

    @Test
    @DisplayName("pozycja nie liczy zaległych z importu, bo te ustąpią miejsca")
    void submit_whenOthersWait_returnsPositionAheadOfBacklog() {

        // given
        reel("bot-reel-1").insert(jdbcClient);
        reel("bot-reel-2").insert(jdbcClient);
        reel("import-1").source(ReelSource.META_EXPORT).age(Duration.ofDays(1)).insert(jdbcClient);
        reel("working-1").status(ReelStatus.DOWNLOADING).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        assertThat(result).isEqualTo(new Queued(3));
    }

    @Test
    @DisplayName("rolka, która już czeka, nie wchodzi do kolejki drugi raz, a odpowiedź podaje jej miejsce")
    void submit_whenReelAlreadyWaits_returnsItsPosition() {

        // given
        reel("older-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel(CODE).chatId(CHAT).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        assertThat(result).isEqualTo(new Queued(2));
        assertThat(reelRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("pozycja nie liczy rolek odłożonych na później, bo te przepuszczą nową")
    void submit_whenOthersWaitForRetry_doesNotCountThem() {

        // given
        Instant tomorrow = Instant.now().plus(Duration.ofDays(1));
        reel("gone-reel").attempts(3).nextAttemptAt(tomorrow).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        assertThat(result).isEqualTo(new Queued(1));
    }

    @ParameterizedTest
    @DisplayName("rolka w toku zostaje w swoim kroku")
    @EnumSource(names = {"DOWNLOADING", "DOWNLOADED", "ANALYZING"})
    void submit_whenReelIsInProgress_returnsInProgress(ReelStatus status) {

        // given
        reel(CODE).status(status).chatId(CHAT).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        assertThat(result).isEqualTo(new InProgress());
        assertThat(storedStatus()).isEqualTo(status);
    }

    @Test
    @DisplayName("gotowa rolka zostaje gotowa, a czat dostanie jej notatkę")
    void submit_whenReelIsAnalyzed_returnsAlreadyAnalyzed() {

        // given
        reel(CODE).status(ReelStatus.ANALYZED).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new AlreadyAnalyzed()),
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.ANALYZED),
            () -> assertThat(stored.getChatId()).isEqualTo(CHAT));
    }

    @Test
    @DisplayName("nieudana rolka wysłana ponownie zaczyna od zera")
    void submit_whenReelHasFailed_requeuesIt() {

        // given
        reel(CODE).status(ReelStatus.FAILED).attempts(4).source(ReelSource.META_EXPORT)
            .collection("Przepisy").insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new Queued(1)),
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW),
            () -> assertThat(stored.getAttempts()).isZero(),
            () -> assertThat(stored.getLastError()).isNull(),
            () -> assertThat(stored.getSource()).isEqualTo(ReelSource.META_EXPORT),
            () -> assertThat(stored.getChatId()).isEqualTo(CHAT),
            () -> assertThat(stored.getCollection()).isEqualTo("Przepisy"));
    }

    @Test
    @DisplayName("po nieudanej analizie wystarczy nowa analiza, bo film już jest na dysku")
    void submit_whenVideoIsOnDisk_skipsDownload() throws IOException {

        // given
        Files.createDirectories(videoDirectory);
        Files.writeString(videoDirectory.resolve(CODE + ".mp4"), "film");
        reel(CODE).status(ReelStatus.FAILED).attempts(4).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        Files.delete(videoDirectory.resolve(CODE + ".mp4"));
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new InProgress()),
            () -> assertThat(stored.getStatus()).isEqualTo(ReelStatus.DOWNLOADED),
            () -> assertThat(stored.getAttempts()).isZero());
    }

    @Test
    @DisplayName("link wysłany jeszcze raz nie czeka na następną próbę do jutra")
    void submit_whenReelWaitsForRetry_triesAtOnce() {

        // given
        Instant tomorrow = Instant.now().plus(Duration.ofDays(1));
        reel(CODE).attempts(3).nextAttemptAt(tomorrow).chatId(CHAT).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new Queued(1)),
            () -> assertThat(stored.getNextAttemptAt()).isNull(),
            () -> assertThat(stored.getAttempts()).isEqualTo(3));
    }

    @Test
    @DisplayName("zaległa rolka z importu przejmuje czat i pierwszeństwo bota")
    void submit_whenBacklogReelIsSentByBot_promotesIt() {

        // given
        reel(CODE).source(ReelSource.META_EXPORT).collection("Przepisy").insert(jdbcClient);
        reel("import-old").source(ReelSource.META_EXPORT).age(Duration.ofDays(1)).insert(jdbcClient);

        // when
        SubmitResult result = reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);

        // then
        Reel stored = stored();
        assertAll(
            () -> assertThat(result).isEqualTo(new Queued(1)),
            () -> assertThat(stored.getSource()).isEqualTo(ReelSource.META_EXPORT),
            () -> assertThat(stored.getChatId()).isEqualTo(CHAT),
            () -> assertThat(stored.getCollection()).isEqualTo("Przepisy"));
    }

    @Test
    @DisplayName("ten sam link wysłany kilka razy naraz tworzy jedną rolkę")
    void submit_whenCalledConcurrently_createsSingleReel() throws Exception {

        // given
        Callable<SubmitResult> submit =
            () -> reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);
        List<Callable<SubmitResult>> submits = Stream.generate(() -> submit).limit(8).toList();

        // when
        List<Future<SubmitResult>> results;
        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {

            results = executor.invokeAll(submits);
        }

        // then
        List<SubmitResult> outcomes = results.stream().map(Future::resultNow).toList();
        assertThat(outcomes).containsOnly(new Queued(1));
        assertThat(reelRepository.count()).isEqualTo(1);
    }

    private ReelStatus storedStatus() {

        Reel reel = stored();
        return reel.getStatus();
    }

    private Reel stored() {

        return reelRepository.findByShortcode(CODE).orElseThrow();
    }
}
