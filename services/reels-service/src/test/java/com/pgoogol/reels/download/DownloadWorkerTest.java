package com.pgoogol.reels.download;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.port.VideoDownloader;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Cała droga rolki przez pobieranie. Instagrama udaje mock portu z {@link IntegrationTest}. */
@IntegrationTest
class DownloadWorkerTest {

    @Autowired
    private DownloadWorker downloadWorker;

    @Autowired
    private VideoDownloader videoDownloader;

    @Autowired
    private SilentReels silentReels;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void forgetSilentReels() {

        silentReels.clear();
    }

    @Test
    @DisplayName("pusta kolejka nie rusza Instagrama")
    void downloadNext_whenQueueIsEmpty_doesNothing() {

        // when
        downloadWorker.downloadNext();

        // then
        verifyNoInteractions(videoDownloader);
    }

    @Test
    @DisplayName("jedno wywołanie pobiera jedną rolkę")
    void downloadNext_whenTwoReelsWait_downloadsOnlyTheOldest() {

        // given
        reel("older-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel("newer-reel").insert(jdbcClient);
        when(videoDownloader.download(new Shortcode("older-reel"))).thenReturn(
            new Downloaded("older-reel.mp4", Optional.empty(), Optional.empty(),
                Duration.ofSeconds(30)));

        // when
        downloadWorker.downloadNext();

        // then
        assertThat(statusOf("older-reel")).isEqualTo(ReelStatus.DOWNLOADED);
        assertThat(statusOf("newer-reel")).isEqualTo(ReelStatus.NEW);
    }

    @Test
    @DisplayName("po blokadzie następna rolka nie rusza, bo przerwa leży w bazie")
    void downloadNext_whenBlocked_leavesRemainingReelsInQueue() {

        // given
        reel("first-reel").age(Duration.ofHours(1)).insert(jdbcClient);
        reel("second-reel").insert(jdbcClient);
        when(videoDownloader.download(any())).thenReturn(new Blocked("blokada"));

        // when
        downloadWorker.downloadNext();
        downloadWorker.downloadNext();

        // then
        verify(videoDownloader).download(any());
        assertThat(statusOf("first-reel")).isEqualTo(ReelStatus.NEW);
        assertThat(statusOf("second-reel")).isEqualTo(ReelStatus.NEW);
    }

    @Test
    @DisplayName("nieoczekiwany wyjątek zużywa próbę i nie gubi rolki")
    void downloadNext_whenDownloaderThrows_retriesReelLater() {

        // given
        reel("broken-reel").insert(jdbcClient);
        when(videoDownloader.download(any())).thenThrow(new IllegalArgumentException("zły JSON"));

        // when
        downloadWorker.downloadNext();

        // then
        Reel stored = stored("broken-reel");
        assertThat(stored.getStatus()).isEqualTo(ReelStatus.NEW);
        assertThat(stored.getAttempts()).isEqualTo(1);
        assertThat(stored.getLastError()).contains("zły JSON");
    }

    private ReelStatus statusOf(String shortcode) {

        Reel reel = stored(shortcode);
        return reel.getStatus();
    }

    private Reel stored(String shortcode) {

        return reelRepository.findByShortcode(shortcode).orElseThrow();
    }
}
