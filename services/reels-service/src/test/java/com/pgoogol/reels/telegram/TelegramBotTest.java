package com.pgoogol.reels.telegram;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.pgoogol.reels.telegram.FakeTelegram.CHAT;
import static com.pgoogol.reels.telegram.FakeTelegram.FIRST_UPDATE;
import static com.pgoogol.reels.telegram.FakeTelegram.questionForMessages;
import static com.pgoogol.reels.telegram.FakeTelegram.sentMessage;
import static com.pgoogol.reels.telegram.FakeTelegram.textFrom;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TelegramBotTest {

    private static final long STRANGER = 666L;

    @RegisterExtension
    private static final FakeTelegram TELEGRAM = new FakeTelegram();

    @Mock
    private BotReplies botReplies;

    private TelegramBot bot;

    @BeforeEach
    void createBot() {

        TELEGRAM.acceptsMessages();
        TelegramProperties properties = TELEGRAM.properties();
        TelegramClient telegramClient = new TelegramClient(properties, Clock.systemUTC());
        bot = new TelegramBot(telegramClient, botReplies, properties);
    }

    @Test
    @DisplayName("odpowiada na każdą wiadomość ze swojego czatu")
    void receive_whenOwnerWrites_replies() {

        // given
        TELEGRAM.hasMessages(textFrom(CHAT, "pierwsza"), textFrom(CHAT, "druga"));
        when(botReplies.replyTo("pierwsza", CHAT)).thenReturn("odpowiedź 1");
        when(botReplies.replyTo("druga", CHAT)).thenReturn("odpowiedź 2");

        // when
        bot.receive();

        // then
        verifySent("odpowiedź 1");
        verifySent("odpowiedź 2");
    }

    @Test
    @DisplayName("obcy czat nie dostaje odpowiedzi, a jego link nie trafia do kolejki")
    void receive_whenStrangerWrites_ignoresHim() {

        // given
        TELEGRAM.hasMessages(textFrom(STRANGER, "https://www.instagram.com/reel/DehZj9wggt0/"));

        // when
        bot.receive();

        // then
        verifyNoInteractions(botReplies);
        TELEGRAM.verify(0, sentMessage());
    }

    @Test
    @DisplayName("obsłużonej wiadomości nie odbiera drugi raz")
    void receive_whenCalledAgain_asksForNextMessages() {

        // given
        TELEGRAM.hasMessages(textFrom(STRANGER, "pierwsza"), textFrom(STRANGER, "druga"));
        bot.receive();

        // when
        bot.receive();

        // then
        int next = FIRST_UPDATE + 2;
        TELEGRAM.verify(questionForMessages()
            .withRequestBody(matchingJsonPath("$.offset", equalTo(String.valueOf(next)))));
    }

    @Test
    @DisplayName("po awarii prosi o ponowne wysłanie i obsługuje resztę wiadomości")
    void receive_whenReplyFails_asksToResendAndGoesOn() {

        // given
        TELEGRAM.hasMessages(textFrom(CHAT, "pechowa"), textFrom(CHAT, "druga"));
        when(botReplies.replyTo("pechowa", CHAT)).thenThrow(new IllegalStateException("brak bazy"));
        when(botReplies.replyTo("druga", CHAT)).thenReturn("odpowiedź 2");

        // when
        bot.receive();

        // then
        TELEGRAM.verify(sentMessage()
            .withRequestBody(matchingJsonPath("$.text", containing("Wyślij go jeszcze raz"))));
        verifySent("odpowiedź 2");
    }

    @Test
    @DisplayName("na zdjęcie bez tekstu też odpowiada")
    void receive_whenMessageHasNoText_replies() {

        // given
        TELEGRAM.hasMessages("""
            {"message_id": 7, "date": 1798000000, "chat": {"id": 42, "type": "private"},
             "photo": [{"file_id": "a", "file_unique_id": "b", "width": 9, "height": 9}]}""");
        when(botReplies.replyTo("", CHAT)).thenReturn("nie ma linku");

        // when
        bot.receive();

        // then
        verifySent("nie ma linku");
    }

    private static void verifySent(String text) {

        TELEGRAM.verify(sentMessage()
            .withRequestBody(matchingJsonPath("$.text", equalTo(text))));
    }
}
