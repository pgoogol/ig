package com.pgoogol.reels.domain.download;

import static org.assertj.core.api.Assertions.assertThat;

import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Failure;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.GiveUp;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.RetryAfter;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.ReturnToQueue;
import com.pgoogol.reels.domain.download.FailureReaction.WorkerBreak;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class DownloadFailurePolicyTest {

    private static final String REASON = "powód";

    private final DownloadFailurePolicy policy = new DownloadFailurePolicy();

    static Stream<Failure> definitiveFailures() {

        return Stream.of(new NoVideo(REASON), new Unavailable(REASON));
    }

    @ParameterizedTest
    @DisplayName("gdy filmu na pewno nie będzie, rolka od razu kończy w FAILED")
    @MethodSource("definitiveFailures")
    void react_whenVideoWillNeverBeThere_givesUp(Failure failure) {

        // when
        FailureReaction reaction = policy.react(failure, new DownloadHistory(1, 0, 0));

        // then
        assertThat(reaction.fate()).isEqualTo(new GiveUp());
        assertThat(reaction.workerBreak()).isEmpty();
    }

    @Test
    @DisplayName("chwilowy błąd: 5 minut, 30 minut, 2 godziny i koniec")
    void react_whenFailureIsTransient_retriesThreeTimes() {

        // when
        List<ReelFate> fates = fatesOfFourAttempts(new Transient(REASON));

        // then
        assertThat(fates).containsExactly(
            new RetryAfter(Duration.ofMinutes(5)),
            new RetryAfter(Duration.ofMinutes(30)),
            new RetryAfter(Duration.ofHours(2)),
            new GiveUp());
    }

    @Test
    @DisplayName("pusta odpowiedź: 30 minut, 6 godzin, 24 godziny i koniec")
    void react_whenResponseIsEmpty_retriesWithLongDelays() {

        // when
        List<ReelFate> fates = fatesOfFourAttempts(new EmptyResponse(REASON));

        // then
        assertThat(fates).containsExactly(
            new RetryAfter(Duration.ofMinutes(30)),
            new RetryAfter(Duration.ofHours(6)),
            new RetryAfter(Duration.ofHours(24)),
            new GiveUp());
    }

    @ParameterizedTest
    @DisplayName("dopiero trzecia różna rolka bez odpowiedzi zatrzymuje worker")
    @CsvSource({"1, false", "2, false", "3, true", "4, true"})
    void react_whenManyReelsGetEmptyResponse_pausesWorker(int silentReels, boolean paused) {

        // when
        FailureReaction reaction =
            policy.react(new EmptyResponse(REASON), new DownloadHistory(1, silentReels, 0));

        // then
        assertThat(reaction.workerBreak().isPresent()).isEqualTo(paused);
        assertThat(reaction.fate()).isEqualTo(new RetryAfter(Duration.ofMinutes(30)));
    }

    @ParameterizedTest
    @DisplayName("każda kolejna blokada wydłuża przerwę, najwyżej do 12 godzin")
    @CsvSource({"0, PT30M, 1", "1, PT2H, 2", "2, PT12H, 3", "7, PT12H, 8"})
    void react_whenBlockedAgain_makesLongerBreak(int previousBlocks, Duration expected,
                                                 int blocksInRow) {

        // when
        FailureReaction reaction =
            policy.react(new Blocked(REASON), new DownloadHistory(1, 0, previousBlocks));

        // then
        assertThat(reaction.workerBreak()).contains(new WorkerBreak(expected, blocksInRow));
    }

    @Test
    @DisplayName("pierwsza blokada nie zabiera rolce próby")
    void react_whenBlockedForTheFirstTime_returnsReelToQueue() {

        // when
        FailureReaction reaction =
            policy.react(new Blocked(REASON), new DownloadHistory(4, 0, 0));

        // then
        assertThat(reaction.fate()).isEqualTo(new ReturnToQueue());
    }

    @Test
    @DisplayName("rolka, która wciąż wywołuje blokadę, nie zatrzyma kolejki na zawsze")
    void react_whenReelKeepsCausingBlocks_eventuallyGivesUp() {

        // given
        Failure blocked = new Blocked(REASON);

        // when
        FailureReaction second = policy.react(blocked, new DownloadHistory(1, 0, 1));
        FailureReaction last = policy.react(blocked, new DownloadHistory(4, 0, 1));

        // then
        assertThat(second.fate()).isEqualTo(new RetryAfter(Duration.ofMinutes(30)));
        assertThat(last.fate()).isEqualTo(new GiveUp());
    }

    @Test
    @DisplayName("zepsute otoczenie daje krótką przerwę i nie liczy się jako blokada")
    void react_whenEnvironmentIsBroken_pausesWithoutUsingAttempt() {

        // when
        FailureReaction reaction =
            policy.react(new Misconfigured(REASON), new DownloadHistory(1, 0, 2));

        // then
        assertThat(reaction.fate()).isEqualTo(new ReturnToQueue());
        assertThat(reaction.workerBreak())
            .contains(new WorkerBreak(Duration.ofMinutes(15), 2));
    }

    private List<ReelFate> fatesOfFourAttempts(Failure failure) {

        return IntStream.rangeClosed(1, 4)
            .mapToObj(attempt -> policy.react(failure, new DownloadHistory(attempt, 1, 0)))
            .map(FailureReaction::fate)
            .toList();
    }
}
