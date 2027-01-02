package com.pgoogol.reels.notification;

import static com.pgoogol.reels.reel.ReelRow.reel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.IntegrationTest;
import com.pgoogol.reels.analysis.AnalysisFixtures;
import com.pgoogol.reels.analysis.AnalysisOutcomeService;
import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.notification.Notification;
import com.pgoogol.reels.domain.notification.Notification.NoteReady;
import com.pgoogol.reels.domain.notification.Notification.ReelDelayed;
import com.pgoogol.reels.domain.notification.Notification.ReelFailed;
import com.pgoogol.reels.domain.notification.Notification.StepPaused;
import com.pgoogol.reels.domain.port.NotificationSender;
import com.pgoogol.reels.ingest.ReelIngestService;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Droga wyniku z bazy na czat. Telegram udaje mock portu z {@link IntegrationTest}. */
@IntegrationTest
class NotificationWorkerTest {

    private static final long CHAT = 42L;
    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");
    private static final Analyzed ANALYZED = AnalysisFixtures.analyzed();
    private static final Notification READY = new NoteReady(SHORTCODE, ANALYZED.note());
    private static final Notification FAILED = new ReelFailed(SHORTCODE, "poprzedni błąd");
    private static final Notification DELAYED = new ReelDelayed(SHORTCODE, "poprzedni błąd");
    private static final Notification LIMIT = new StepPaused(WorkerStep.ANALYSIS, "limit");

    @Autowired
    private NotificationWorker notificationWorker;

    @Autowired
    private NotificationSender notificationSender;

    @Autowired
    private AnalysisOutcomeService analysisOutcomeService;

    @Autowired
    private ReelIngestService reelIngestService;

    @Autowired
    private ReelQueue reelQueue;

    @Autowired
    private ReelRepository reelRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    @DisplayName("gotowa notatka idzie na czat raz, także po restarcie, bo pamięta o tym baza")
    void sendNext_whenNoteIsReady_sendsItOnce() {

        // given
        noteFor(CHAT);
        telegramWorks();

        // when
        runTimes(2);

        // then
        verify(notificationSender).send(READY);
    }

    @Test
    @DisplayName("nieudana rolka też wraca na czat, razem z powodem")
    void sendNext_whenReelFailed_sendsReason() {

        // given
        reel(SHORTCODE.value()).status(ReelStatus.FAILED).chatId(CHAT).insert(jdbcClient);
        telegramWorks();

        // when
        runTimes(2);

        // then
        verify(notificationSender).send(FAILED);
    }

    @Test
    @DisplayName("wynik rolki, o którą czat nie prosił, i rolka w toku nie ruszają Telegrama")
    void sendNext_whenNobodyWaits_sendsNothing() {

        // given
        reel("import-reel").source(ReelSource.META_EXPORT).status(ReelStatus.FAILED)
            .insert(jdbcClient);
        reel("working-reel").status(ReelStatus.ANALYZING).chatId(CHAT).insert(jdbcClient);

        // when
        notificationWorker.sendNext();

        // then
        verifyNoInteractions(notificationSender);
    }

    @Test
    @DisplayName("nieudana wysyłka powtarza się bez nowej analizy")
    void sendNext_whenTelegramIsSilent_triesAgain() {

        // given
        noteFor(CHAT);
        when(notificationSender.send(any())).thenReturn(false, false, true);

        // when
        runTimes(4);

        // then
        verify(notificationSender, times(3)).send(READY);
        assertThat(stored().getStatus()).isEqualTo(ReelStatus.ANALYZED);
    }

    @Test
    @DisplayName("ten sam link wysłany drugi raz przynosi notatkę jeszcze raz")
    void sendNext_whenChatAsksAgain_sendsNoteAgain() {

        // given
        noteFor(CHAT);
        telegramWorks();
        notificationWorker.sendNext();

        // when
        reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);
        notificationWorker.sendNext();

        // then
        verify(notificationSender, times(2)).send(READY);
    }

    @Test
    @DisplayName("link wysłany od nowa w trakcie wysyłki nadal ma dokąd wrócić")
    void sendNext_whenReelIsRequeuedMeanwhile_keepsChat() {

        // given
        reel(SHORTCODE.value()).status(ReelStatus.FAILED).chatId(CHAT).insert(jdbcClient);
        when(notificationSender.send(FAILED)).thenAnswer(sending -> {

            reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);
            return true;
        });

        // when
        notificationWorker.sendNext();

        // then
        assertThat(stored().getChatId()).isEqualTo(CHAT);
    }

    @Test
    @DisplayName("o próbie przełożonej na jutro czat dowiaduje się raz")
    void sendNext_whenRetryIsTomorrow_saysSoOnce() {

        // given
        retryIn(Duration.ofDays(1));
        telegramWorks();

        // when
        runTimes(2);

        // then
        verify(notificationSender).send(DELAYED);
    }

    @Test
    @DisplayName("krótkie czekanie na następną próbę nie zawraca głowy")
    void sendNext_whenRetryIsSoon_sendsNothing() {

        // given
        retryIn(Duration.ofHours(1));

        // when
        notificationWorker.sendNext();

        // then
        verifyNoInteractions(notificationSender);
    }

    @Test
    @DisplayName("po wyniku i nowej wysyłce linku następne opóźnienie jest znowu nowiną")
    void sendNext_whenDelayReturnsAfterResult_saysSoAgain() {

        // given
        retryIn(Duration.ofDays(1));
        telegramWorks();
        notificationWorker.sendNext();
        jdbcClient.sql("update reel set status = 'FAILED', next_attempt_at = null").update();
        notificationWorker.sendNext();

        // when
        reelIngestService.submit(SHORTCODE, ReelSource.TELEGRAM, null, CHAT);
        jdbcClient.sql("""
            update reel
            set next_attempt_at = now() + interval '1 day', last_error = 'poprzedni błąd'
            """).update();
        notificationWorker.sendNext();

        // then
        verify(notificationSender, times(2)).send(DELAYED);
    }

    @Test
    @DisplayName("alarm wyprzedza notatki")
    void sendNext_whenStepIsPaused_sendsAlarmFirst() {

        // given
        noteFor(CHAT);
        reelQueue.pause(WorkerStep.ANALYSIS, "limit");
        telegramWorks();

        // when
        runTimes(2);

        // then
        InOrder order = inOrder(notificationSender);
        order.verify(notificationSender).send(LIMIT);
        order.verify(notificationSender).send(READY);
    }

    @Test
    @DisplayName("ta sama przerwa odnawiana co pół godziny budzi jeden alarm")
    void sendNext_whenSamePauseIsRenewed_alarmsOnce() {

        // given
        telegramWorks();

        // when
        pauseAndSend("limit");
        pauseAndSend("limit");

        // then
        verify(notificationSender).send(LIMIT);
    }

    @Test
    @DisplayName("nowy powód to nowy alarm")
    void sendNext_whenReasonChanges_alarmsAgain() {

        // given
        telegramWorks();

        // when
        pauseAndSend("limit");
        pauseAndSend("zły klucz");

        // then
        verify(notificationSender).send(LIMIT);
        verify(notificationSender).send(new StepPaused(WorkerStep.ANALYSIS, "zły klucz"));
    }

    @Test
    @DisplayName("po udanej analizie ten sam powód znowu budzi alarm")
    void sendNext_whenOutageReturnsAfterSuccess_alarmsAgain() {

        // given
        telegramWorks();
        pauseAndSend("limit");
        noteFor(null);

        // when
        pauseAndSend("limit");

        // then
        verify(notificationSender, times(2)).send(LIMIT);
    }

    private void noteFor(Long chatId) {

        reel(SHORTCODE.value()).status(ReelStatus.ANALYZING).chatId(chatId).insert(jdbcClient);
        analysisOutcomeService.save(SHORTCODE, ANALYZED);
    }

    private void retryIn(Duration delay) {

        Instant attemptAt = Instant.now().plus(delay);
        reel(SHORTCODE.value()).attempts(3).nextAttemptAt(attemptAt).chatId(CHAT)
            .insert(jdbcClient);
    }

    private void telegramWorks() {

        when(notificationSender.send(any())).thenReturn(true);
    }

    private void pauseAndSend(String reason) {

        reelQueue.pause(WorkerStep.ANALYSIS, reason);
        notificationWorker.sendNext();
    }

    private void runTimes(int count) {

        IntStream.range(0, count).forEach(run -> notificationWorker.sendNext());
    }

    private Reel stored() {

        return reelRepository.findByShortcode(SHORTCODE.value()).orElseThrow();
    }
}
