package com.pgoogol.reels.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.ingest.SubmitResult.AlreadyAnalyzed;
import com.pgoogol.reels.domain.ingest.SubmitResult.InProgress;
import com.pgoogol.reels.domain.ingest.SubmitResult.Queued;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.ingest.ReelIngestService;
import com.pgoogol.reels.reel.QueueStatus;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.WorkerPause;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BotRepliesTest {

    private static final long CHAT = 42L;

    @Mock
    private ReelIngestService reelIngestService;

    @Mock
    private ReelQueue reelQueue;

    private BotReplies replies;

    @BeforeEach
    void createReplies() {

        replies = new BotReplies(text -> text.replace("/share/BAbc_12-X", "/reel/DehZj9wggt0"),
            new ShortcodeParser(), reelIngestService, reelQueue);
    }

    @Test
    @DisplayName("link trafia do kolejki, a odpowiedź podaje miejsce")
    void replyTo_whenTextHasLink_submitsReel() {

        // given
        submitReturns("DehZj9wggt0", new Queued(3));

        // when
        String reply =
            replies.replyTo("Zobacz: https://www.instagram.com/reel/DehZj9wggt0/?igsh=x", CHAT);

        // then
        assertThat(reply).isEqualTo("Przyjęte, w kolejce: 3");
    }

    @Test
    @DisplayName("link z przycisku „Udostępnij\" działa jak zwykły")
    void replyTo_whenLinkIsShared_submitsReelItLeadsTo() {

        // given
        submitReturns("DehZj9wggt0", new Queued(1));

        // when
        String reply = replies.replyTo("https://www.instagram.com/share/BAbc_12-X", CHAT);

        // then
        assertThat(reply).isEqualTo("Przyjęte, w kolejce: 1");
    }

    @Test
    @DisplayName("każdy link z jednej wiadomości ma swój wiersz, w tej samej kolejności")
    void replyTo_whenTextHasManyLinks_answersEachInOrder() {

        // given
        submitReturns("AAAAAAAAAAA", new InProgress());
        submitReturns("BBBBBBBBBBB", new Queued(1));
        submitReturns("CCCCCCCCCCC", new AlreadyAnalyzed());
        String text = """
            https://www.instagram.com/reel/AAAAAAAAAAA/
            https://www.instagram.com/p/BBBBBBBBBBB/ https://www.instagram.com/reel/CCCCCCCCCCC/""";

        // when
        String reply = replies.replyTo(text, CHAT);

        // then
        assertThat(reply).isEqualTo("""
            Ta rolka już się przetwarza
            Przyjęte, w kolejce: 1
            Ta notatka już jest, zaraz ją wyślę""");
    }

    @Test
    @DisplayName("bez linku podpowiada, co wysłać")
    void replyTo_whenTextHasNoLink_explains() {

        // when
        String reply = replies.replyTo("/start", CHAT);

        // then
        assertThat(reply).startsWith("Nie widzę tu rolki").contains("/status");
        verifyNoInteractions(reelIngestService);
    }

    @Test
    @DisplayName("/status podaje długość kolejki i powody przerw")
    void replyTo_whenAskedForStatus_describesQueue() {

        // given
        WorkerPause pause = new WorkerPause(WorkerStep.ANALYSIS, Instant.now(),
            "Wyczerpany dzienny limit Gemini");
        when(reelQueue.getStatus()).thenReturn(new QueueStatus(3, 1, 7, 15, List.of(pause)));

        // when
        String reply = replies.replyTo("/status", CHAT);

        // then
        assertThat(reply).isEqualTo("""
            Do pobrania: 3
            Do analizy: 1
            Pobrane przez ostatnią dobę: 7
            Analiza stoi. Powód: Wyczerpany dzienny limit Gemini""");
    }

    private void submitReturns(String code, SubmitResult result) {

        Shortcode shortcode = new Shortcode(code);
        when(reelIngestService.submit(shortcode, ReelSource.TELEGRAM, null, CHAT))
            .thenReturn(result);
    }
}
