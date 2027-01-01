package com.pgoogol.reels.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.analysis.AnalysisFixtures;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.notification.Notification;
import com.pgoogol.reels.domain.notification.Notification.NoteReady;
import com.pgoogol.reels.domain.notification.Notification.ReelDelayed;
import com.pgoogol.reels.domain.notification.Notification.ReelFailed;
import com.pgoogol.reels.domain.notification.Notification.StepPaused;
import com.pgoogol.reels.domain.render.MarkdownFormatter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TelegramNotificationSenderTest {

    private static final Shortcode SHORTCODE = new Shortcode("DehZj9wggt0");
    private static final Notification NOTE =
        new NoteReady(SHORTCODE, AnalysisFixtures.analyzed().note());

    @Mock
    private TelegramClient telegramClient;

    private TelegramNotificationSender sender;

    @BeforeEach
    void createSender() {

        sender = new TelegramNotificationSender(telegramClient, new TelegramNoteFormatter(),
            new MarkdownFormatter());
    }

    @Test
    @DisplayName("po notatce przychodzi ten sam tekst w pliku")
    void send_whenNoteIsReady_sendsMessageThenFile() {

        // given
        when(telegramClient.sendHtml(any())).thenReturn(true);
        when(telegramClient.sendFile(any(), any())).thenReturn(true);

        // when
        boolean done = sender.send(NOTE);

        // then
        assertThat(done).isTrue();
        InOrder order = inOrder(telegramClient);
        order.verify(telegramClient).sendHtml(startsWith("<b>Żelazne nogi</b>"));
        order.verify(telegramClient).sendFile(eq("DehZj9wggt0.md"), startsWith("# Żelazne nogi"));
    }

    @Test
    @DisplayName("gdy Telegram nie odpowiada, notatka czeka razem z plikiem")
    void send_whenTelegramIsSilent_isNotDone() {

        // given
        when(telegramClient.sendHtml(any())).thenReturn(false);

        // when / then
        assertThat(sender.send(NOTE)).isFalse();
        verify(telegramClient, never()).sendFile(any(), any());
    }

    @Test
    @DisplayName("nieudana rolka podaje powód i link do ponowienia")
    void send_whenReelFailed_explainsWhy() {

        // when
        sender.send(new ReelFailed(SHORTCODE, "W tym poście nie ma filmu"));

        // then
        verify(telegramClient).sendText("""
            Z tej rolki nie będzie notatki: https://www.instagram.com/reel/DehZj9wggt0/
            Powód: W tym poście nie ma filmu
            Żeby spróbować od nowa, wyślij link jeszcze raz.""");
    }

    @Test
    @DisplayName("przełożona próba podaje powód i sposób, żeby nie czekać")
    void send_whenReelIsDelayed_saysWhenAndWhy() {

        // when
        sender.send(new ReelDelayed(SHORTCODE, "Instagram nie odesłał rolki"));

        // then
        verify(telegramClient).sendText("""
            Tej rolki jeszcze nie mam: https://www.instagram.com/reel/DehZj9wggt0/
            Powód: Instagram nie odesłał rolki
            Następna próba za dobę. Żeby nie czekać, wyślij link jeszcze raz.""");
    }

    @Test
    @DisplayName("alarm mówi, co stoi i dlaczego")
    void send_whenStepIsPaused_namesStepAndReason() {

        // when
        sender.send(new StepPaused(WorkerStep.DOWNLOAD, "Brak połączenia z siecią"));

        // then
        verify(telegramClient).sendText(startsWith("Pobieranie stoi."));
        verify(telegramClient).sendText(contains("Powód: Brak połączenia z siecią"));
    }
}
