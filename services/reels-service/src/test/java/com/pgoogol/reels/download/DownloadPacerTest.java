package com.pgoogol.reels.download;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DownloadPacerTest {

    private static final Instant START = Instant.parse("2026-12-26T12:00:00Z");

    @Mock
    private Clock clock;

    @Test
    @DisplayName("po starcie nie trzeba czekać")
    void isReady_whenNothingWasDownloaded_returnsTrue() {

        // given
        DownloadPacer pacer = pacer();
        when(clock.instant()).thenReturn(START);

        // when / then
        assertThat(pacer.isReady()).isTrue();
    }

    @Test
    @DisplayName("następna rolka rusza po 60–120 sekundach")
    void isReady_afterBreakStarted_waitsBetweenOneAndTwoMinutes() {

        // given
        DownloadPacer pacer = pacer();
        when(clock.instant())
            .thenReturn(START, START.plusSeconds(59), START.plusSeconds(120));

        // when
        pacer.startBreak();

        // then
        assertThat(pacer.isReady()).isFalse();
        assertThat(pacer.isReady()).isTrue();
    }

    private DownloadPacer pacer() {

        DownloadProperties properties =
            new DownloadProperties(Duration.ofSeconds(60), Duration.ofSeconds(60));
        return new DownloadPacer(properties, clock);
    }
}
