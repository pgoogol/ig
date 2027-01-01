package com.pgoogol.reels.download;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.port.VideoDownloader;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Cała droga rolki przez pobieranie. Instagrama udaje mock portu z {@link IntegrationTest}. */
@IntegrationTest
class DownloadWorkerTest {

    private static final DownloadResult VIDEO = new Downloaded("film.mp4", Optional.empty(),
        Optional.empty(), Duration.ofSeconds(30));
    private static final DownloadResult SILENCE = new Transient("cisza");

    @Autowired
    private DownloadWorker downloadWorker;

    @Autowired
    private VideoDownloader videoDownloader;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("pusta kolejka nie rusza Instagrama")
    void downloadNext_whenQueueIsEmpty_doesNothing() {

        // when
        downloadWorker.downloadNext();

        // then
        verifyNoInteractions(videoDownloader);
    }

    @Test
    @DisplayName("jedno wywołanie pobiera jedną, najstarszą rolkę")
    void downloadNext_whenTwoReelsWait_downloadsOnlyTheOldest() {

        // given
        reel("older-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel("newer-reel").insert(jdbcClient);
        when(videoDownloader.download(new Shortcode("older-reel"))).thenReturn(VIDEO);

        // when
        downloadWorker.downloadNext();

        // then
        assertThat(statusOf("older-reel")).isEqualTo(ReelStatus.DOWNLOADED);
        assertThat(statusOf("newer-reel")).isEqualTo(ReelStatus.NEW);
    }

    @Test
    @DisplayName("trzy różne rolki z rzędu bez odpowiedzi zatrzymują pobieranie")
    void downloadNext_whenThirdReelInRowFails_pausesDownloading() {

        // given
        reelsWait(5);
        when(videoDownloader.download(any())).thenReturn(SILENCE);

        // when
        runTimes(5);

        // then
        verify(videoDownloader, times(3)).download(any());
    }

    @Test
    @DisplayName("pobrana rolka zaczyna liczenie od nowa")
    void downloadNext_whenSuccessSplitsFailures_countsFromSuccess() {

        // given
        reelsWait(8);
        when(videoDownloader.download(any()))
            .thenReturn(SILENCE, SILENCE, VIDEO, SILENCE, SILENCE, SILENCE);

        // when
        runTimes(8);

        // then
        verify(videoDownloader, times(6)).download(any());
    }

    @Test
    @DisplayName("awaria otoczenia zatrzymuje pobieranie od razu")
    void downloadNext_whenEnvironmentIsBroken_pausesAfterFirstReel() {

        // given
        reelsWait(2);
        when(videoDownloader.download(any())).thenReturn(new Misconfigured("brak sieci"));

        // when
        runTimes(2);

        // then
        verify(videoDownloader).download(any());
    }

    @Test
    @DisplayName("opis, którego baza nie przyjmie, zużywa próbę, więc rolka nie pobiera się bez końca")
    void downloadNext_whenDatabaseRefusesCaption_usesAttempt() {

        // given
        reel("some-reel").insert(jdbcClient);
        when(videoDownloader.download(any())).thenReturn(new Downloaded("film.mp4",
            Optional.empty(), Optional.of("opis \u0000"), Duration.ofSeconds(30)));

        // when
        assertThatThrownBy(() -> downloadWorker.downloadNext())
            .isInstanceOf(DataIntegrityViolationException.class);
        downloadWorker.downloadNext();

        // then
        Reel reel = reelRepository.findByShortcode("some-reel").orElseThrow();
        assertThat(reel.getStatus()).isEqualTo(ReelStatus.NEW);
        assertThat(reel.getAttempts()).isEqualTo(1);
        verify(videoDownloader).download(any());
    }

    @Test
    @DisplayName("analiza, która czeka na ponowienie, nie wygląda na blokadę Instagrama")
    void downloadNext_whenOtherReelsWaitForAnalysis_keepsDownloading() {

        // given
        waitsForAnalysis("analysis-1");
        waitsForAnalysis("analysis-2");
        reel("gone-reel").age(Duration.ofMinutes(2)).insert(jdbcClient);
        reel("next-reel").insert(jdbcClient);
        when(videoDownloader.download(any())).thenReturn(SILENCE);

        // when
        runTimes(2);

        // then
        verify(videoDownloader, times(2)).download(any());
    }

    private void waitsForAnalysis(String shortcode) {

        Instant now = Instant.now();
        reel(shortcode).status(ReelStatus.DOWNLOADED).attempts(1)
            .nextAttemptAt(now.plus(Duration.ofMinutes(10)))
            .downloadStartedAt(now.minus(Duration.ofMinutes(3)))
            .insert(jdbcClient);
    }

    private void reelsWait(int count) {

        IntStream.range(0, count).mapToObj("reel-%d"::formatted)
            .forEach(shortcode -> reel(shortcode).insert(jdbcClient));
    }

    private void runTimes(int count) {

        IntStream.range(0, count).forEach(run -> downloadWorker.downloadNext());
    }

    private ReelStatus statusOf(String shortcode) {

        Reel reel = reelRepository.findByShortcode(shortcode).orElseThrow();
        return reel.getStatus();
    }
}
