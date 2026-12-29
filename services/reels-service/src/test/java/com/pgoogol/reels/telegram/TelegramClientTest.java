package com.pgoogol.reels.telegram;

import static com.github.tomakehurst.wiremock.client.WireMock.absent;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.equalToJson;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.pgoogol.reels.telegram.FakeTelegram.CHAT;
import static com.pgoogol.reels.telegram.FakeTelegram.FIRST_UPDATE;
import static com.pgoogol.reels.telegram.FakeTelegram.TOKEN;
import static com.pgoogol.reels.telegram.FakeTelegram.questionForMessages;
import static com.pgoogol.reels.telegram.FakeTelegram.sentFile;
import static com.pgoogol.reels.telegram.FakeTelegram.sentMessage;
import static com.pgoogol.reels.telegram.FakeTelegram.textFrom;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.telegram.TelegramUpdate.Chat;
import com.pgoogol.reels.telegram.TelegramUpdate.Message;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class TelegramClientTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    @RegisterExtension
    private static final FakeTelegram TELEGRAM = new FakeTelegram();

    private final Clock clock = mock(Clock.class);

    private TelegramClient client;

    @BeforeEach
    void createClient() {

        when(clock.instant()).thenReturn(NOW);
        client = new TelegramClient(TELEGRAM.properties(), clock);
    }

    @Test
    @DisplayName("notatka idzie jako HTML i bez podglądu strony")
    void sendHtml_whenTelegramWorks_sendsFormattedMessage() {

        // given
        TELEGRAM.acceptsMessages();

        // when
        boolean done = client.sendHtml("<b>Żelazne nogi</b>");

        // then
        assertThat(done).isTrue();
        TELEGRAM.verify(sentMessage()
            .withRequestBody(matchingJsonPath("$.chat_id", equalTo("42")))
            .withRequestBody(matchingJsonPath("$.text", equalTo("<b>Żelazne nogi</b>")))
            .withRequestBody(matchingJsonPath("$.parse_mode", equalTo("HTML")))
            .withRequestBody(matchingJsonPath("$.link_preview_options.is_disabled",
                equalTo("true"))));
    }

    @Test
    @DisplayName("zwykły tekst zostaje zwykłym tekstem, nawet gdy wygląda jak znacznik")
    void sendText_whenTextLooksLikeHtml_doesNotFormatIt() {

        // given
        TELEGRAM.acceptsMessages();

        // when
        client.sendText("Powód: <urlopen error>");

        // then
        TELEGRAM.verify(sentMessage()
            .withRequestBody(matchingJsonPath("$.text", equalTo("Powód: <urlopen error>")))
            .withRequestBody(matchingJsonPath("$.parse_mode", absent())));
    }

    @Test
    @DisplayName("plik ma nazwę i polskie znaki")
    void sendFile_whenTelegramWorks_sendsDocument() {

        // given
        TELEGRAM.acceptsMessages();

        // when
        boolean done = client.sendFile("DehZj9wggt0.md", "# Żółta łódź");

        // then
        assertThat(done).isTrue();
        TELEGRAM.verify(sentFile()
            .withRequestBody(containing("filename=\"DehZj9wggt0.md\""))
            .withRequestBody(containing("# Żółta łódź")));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @DisplayName("wiadomość, której Telegram nie przyjmie nigdy, nie blokuje następnych")
    @CsvSource({
        "400, Bad Request: message is too long",
        "403, Forbidden: bot was blocked by the user"
    })
    void sendHtml_whenMessageIsRejected_isDoneAndKeepsSending(int status, String description) {

        // given
        TELEGRAM.refuses(status, description);

        // when / then
        assertThat(client.sendHtml("pierwsza")).isTrue();
        assertThat(client.sendHtml("druga")).isTrue();
        TELEGRAM.verify(2, sentMessage());
    }

    @ParameterizedTest(name = "{0}: {1}")
    @DisplayName("po innym błędzie wiadomość czeka, a bot milczy przez pół minuty")
    @CsvSource({
        "401, Unauthorized",
        "404, Not Found",
        "429, Too Many Requests: retry after 5",
        "500, Internal Server Error"
    })
    void sendHtml_whenTelegramFails_waitsHalfMinute(int status, String description) {

        // given
        TELEGRAM.refuses(status, description);

        // when / then
        assertThat(client.sendHtml("notatka")).isFalse();
        assertThat(client.sendHtml("notatka")).isFalse();
        TELEGRAM.verify(1, sentMessage());
    }

    @Test
    @DisplayName("po pół minuty próbuje znowu")
    void sendHtml_whenSilenceIsOver_triesAgain() {

        // given
        TELEGRAM.answersWithGatewayError();
        client.sendHtml("notatka");
        TELEGRAM.acceptsMessages();
        when(clock.instant()).thenReturn(NOW.plusSeconds(30));

        // when / then
        assertThat(client.sendHtml("notatka")).isTrue();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @DisplayName("odmowa trafia do logu bez adresu, bo w adresie jest token")
    @CsvSource({"400, Bad Request", "401, Unauthorized", "500, Internal Server Error"})
    void sendHtml_whenTelegramFails_doesNotLogToken(int status, String description,
                                                    CapturedOutput output) {

        // given
        TELEGRAM.refuses(status, description);

        // when
        client.sendHtml("notatka");

        // then
        assertThat(output).contains(description).doesNotContain(TOKEN);
    }

    @Test
    @DisplayName("bez sieci token też nie trafia do logu")
    void sendHtml_whenOffline_doesNotLogToken(CapturedOutput output) {

        // given
        TelegramProperties unreachable =
            new TelegramProperties(TOKEN, CHAT, "http://localhost:1");
        TelegramClient offline = new TelegramClient(unreachable, clock);

        // when / then
        assertThat(offline.sendHtml("notatka")).isFalse();
        assertThat(output).contains("Telegram nie odpowiada").doesNotContain(TOKEN);
    }

    @Test
    @DisplayName("bez tokenu niczego nie wysyła i mówi o tym w logu")
    void sendHtml_whenTokenIsMissing_staysSilent(CapturedOutput output) {

        // given
        TelegramProperties empty = new TelegramProperties("", null, TELEGRAM.baseUrl());
        TelegramClient unconfigured = new TelegramClient(empty, clock);

        // when / then
        assertThat(unconfigured.sendHtml("notatka")).isFalse();
        assertThat(unconfigured.receive(0)).isEmpty();
        TELEGRAM.verify(0, postRequestedFor(anyUrl()));
        assertThat(output).contains("bot nie działa");
    }

    @Test
    @DisplayName("pyta o same wiadomości i czeka na nie kilka sekund")
    void receive_whenMessagesWait_returnsThem() {

        // given
        TELEGRAM.hasMessages(textFrom(CHAT, "cześć"));

        // when
        List<TelegramUpdate> updates = client.receive(7);

        // then
        Message message = new Message(new Chat(CHAT), "cześć");
        assertThat(updates).containsExactly(new TelegramUpdate(FIRST_UPDATE, message));
        TELEGRAM.verify(questionForMessages().withRequestBody(equalToJson("""
            {"offset": 7, "timeout": 5, "allowed_updates": ["message"]}""")));
    }

    @Test
    @DisplayName("rodzaj treści, którego jeszcze nie znamy, nie zatrzymuje odbierania")
    void receive_whenContentIsUnknown_stillReadsMessages() {

        // given
        TELEGRAM.hasMessages("""
            {"message_id": 7, "date": 1798000000, "chat": {"id": 42, "type": "private"},
             "rich_message": {"blocks": [{"type": "nowy_blok", "blocks": [{"type": "x"}]}]}}""",
            textFrom(CHAT, "cześć"));

        // when / then
        assertThat(client.receive(0)).hasSize(2);
    }

    @Test
    @DisplayName("błąd przy odbieraniu nie przerywa pracy bota")
    void receive_whenTelegramFails_returnsNothing() {

        // given
        TELEGRAM.refuses(409, "Conflict: terminated by other getUpdates request");

        // when / then
        assertThat(client.receive(0)).isEmpty();
    }
}
