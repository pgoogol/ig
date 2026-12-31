package com.pgoogol.reels.reel;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class QueueStatusTest {

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private WorkerPauseRepository workerPauseRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("kolejka kroku to rolki czekające i ta, nad którą trwa praca, a obok stoi limit")
    void getStatus_whenReelsAreInDifferentStates_countsThemByStep() {

        // given
        reel("waiting-1").insert(jdbcClient);
        reel("waiting-2").insert(jdbcClient);
        reel("downloading").status(ReelStatus.DOWNLOADING).insert(jdbcClient);
        reel("analyzing").status(ReelStatus.ANALYZING).insert(jdbcClient);
        reel("finished").status(ReelStatus.ANALYZED).insert(jdbcClient);
        reel("failed").status(ReelStatus.FAILED).insert(jdbcClient);

        // when
        QueueStatus status = reelQueue.getStatus();

        // then
        assertAll(
            () -> assertThat(status.toDownload()).isEqualTo(3),
            () -> assertThat(status.toAnalyze()).isEqualTo(1),
            () -> assertThat(status.dailyImportLimit()).isEqualTo(2));
    }

    @Test
    @DisplayName("pobrania liczą się z ostatniej doby")
    void getStatus_whenSomeDownloadsAreOld_countsLastDay() {

        // given
        reel("fresh").status(ReelStatus.ANALYZED).insert(jdbcClient);
        reel("old-one").status(ReelStatus.ANALYZED).insert(jdbcClient);
        jdbcClient.sql("""
            update reel set downloaded_at = now() - case shortcode
                when 'fresh' then interval '23 hours' else interval '25 hours' end""").update();

        // when
        QueueStatus status = reelQueue.getStatus();

        // then
        assertThat(status.downloadedLastDay()).isEqualTo(1);
    }

    @Test
    @DisplayName("widać tylko przerwę, która jeszcze trwa")
    void getStatus_whenOnePauseHasEnded_showsTheOther() {

        // given
        Instant now = Instant.now();
        workerPauseRepository.save(
            new WorkerPause(WorkerStep.DOWNLOAD, now.minusSeconds(60), "blokada"));
        workerPauseRepository.save(
            new WorkerPause(WorkerStep.ANALYSIS, now.plusSeconds(60), "limit"));

        // when
        QueueStatus status = reelQueue.getStatus();

        // then
        assertThat(status.pauses()).singleElement()
            .extracting(WorkerPause::getReason)
            .isEqualTo("limit");
    }
}
