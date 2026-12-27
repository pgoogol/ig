package com.pgoogol.reels.telegram;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.jsonResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Serwer, który udaje Telegram. Odpowiedzi mają kształt nagrany z prawdziwego API 27.12.2026. */
final class FakeTelegram extends WireMockExtension {

    static final long CHAT = 42L;
    static final String TOKEN = "123:sekretny-token";
    static final int FIRST_UPDATE = 100;

    private static final String BOT = "/bot" + TOKEN;

    FakeTelegram() {

        super(newInstance().options(wireMockConfig().dynamicPort()));
    }

    TelegramProperties properties() {

        return new TelegramProperties(TOKEN, CHAT, baseUrl());
    }

    void acceptsMessages() {

        String sent = """
            {"ok": true, "result": {"message_id": 8, "date": 1798000000,
             "chat": {"id": 42, "type": "private"}}}""";
        stubFor(post(BOT + "/sendMessage").willReturn(okJson(sent)));
        stubFor(post(BOT + "/sendDocument").willReturn(okJson(sent)));
    }

    void refuses(int status, String description) {

        String body = """
            {"ok": false, "error_code": %d, "description": "%s"}""".formatted(status, description);
        stubFor(post(anyUrl()).willReturn(jsonResponse(body, status)));
    }

    void answersWithGatewayError() {

        stubFor(post(anyUrl()).willReturn(
            aResponse().withStatus(502).withBody("<html>Bad Gateway</html>")));
    }

    /** Wiadomości dostają kolejne numery od {@link #FIRST_UPDATE}. */
    void hasMessages(String... messages) {

        String updates = IntStream.range(0, messages.length)
            .mapToObj(index -> """
                {"update_id": %d, "message": %s}"""
                .formatted(FIRST_UPDATE + index, messages[index]))
            .collect(Collectors.joining(","));
        String body = "{\"ok\": true, \"result\": [%s]}".formatted(updates);
        stubFor(post(BOT + "/getUpdates").willReturn(okJson(body)));
    }

    static String textFrom(long chatId, String text) {

        return """
            {"message_id": 7, "date": 1798000000, "text": "%s",
             "from": {"id": %d, "is_bot": false, "first_name": "Ala", "language_code": "pl"},
             "chat": {"id": %d, "first_name": "Ala", "type": "private"}}"""
            .formatted(text, chatId, chatId);
    }

    static RequestPatternBuilder questionForMessages() {

        return postRequestedFor(urlEqualTo(BOT + "/getUpdates"));
    }

    static RequestPatternBuilder sentMessage() {

        return postRequestedFor(urlEqualTo(BOT + "/sendMessage"));
    }

    static RequestPatternBuilder sentFile() {

        return postRequestedFor(urlEqualTo(BOT + "/sendDocument"));
    }
}
