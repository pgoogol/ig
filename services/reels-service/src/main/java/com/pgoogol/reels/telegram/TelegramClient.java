package com.pgoogol.reels.telegram;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Rozmowa z Bot API na jednym czacie. Nieudane połączenie wraca jako wynik, a nie jako
 * wyjątek: wysyłanie zwraca wtedy {@code false}, bo trzeba spróbować później.
 */
@Slf4j
@Component
public class TelegramClient {

    /** Krótko, bo aplikacja nie zamknie się przed końcem trwającego czekania. */
    private static final int LONG_POLL_SECONDS = 5;

    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Duration SILENCE_AFTER_ERROR = Duration.ofSeconds(30);

    private static final Map<String, Boolean> NO_PREVIEW = Map.of("is_disabled", true);

    private final RestClient restClient;
    private final TelegramProperties properties;
    private final String chatId;
    private final Clock clock;

    private volatile Instant silentUntil = Instant.EPOCH;

    public TelegramClient(TelegramProperties properties, Clock clock) {

        this.properties = properties;
        this.clock = clock;
        chatId = Objects.toString(properties.chatId(), "");
        if (!properties.isComplete()) {

            log.warn("Brak TELEGRAM_BOT_TOKEN albo TELEGRAM_CHAT_ID: bot nie działa");
        }
        // negocjacja HTTP/2 zrywa połączenia bez TLS, a przy jednej wiadomości naraz nic nie daje
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(TIMEOUT)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(TIMEOUT);
        restClient = RestClient.builder()
            .baseUrl("%s/bot%s".formatted(properties.apiUrl(), properties.botToken()))
            .requestFactory(requestFactory)
            .build();
    }

    /** Wcześniejsze niż podana Telegram uznaje za odebrane i już ich nie odda. */
    public List<TelegramUpdate> receive(long firstUpdateId) {

        Map<String, Object> question = Map.of("offset", firstUpdateId,
            "timeout", LONG_POLL_SECONDS, "allowed_updates", List.of("message"));
        Optional<Updates> updates = call(() -> restClient.post()
            .uri("/getUpdates")
            .body(question)
            .retrieve()
            .requiredBody(Updates.class));
        return updates.map(Updates::result).orElseGet(List::of);
    }

    public boolean sendText(String text) {

        return send("/sendMessage",
            Map.of("chat_id", chatId, "text", text, "link_preview_options", NO_PREVIEW));
    }

    public boolean sendHtml(String html) {

        return send("/sendMessage", Map.of("chat_id", chatId, "text", html, "parse_mode", "HTML",
            "link_preview_options", NO_PREVIEW));
    }

    public boolean sendFile(String fileName, String content) {

        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        ByteArrayResource file = new ByteArrayResource(bytes) {

            @Override
            public String getFilename() {

                return fileName;
            }
        };
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("chat_id", chatId);
        form.add("document", file);
        return send("/sendDocument", form);
    }

    private boolean send(String method, Object body) {

        RestClient.RequestBodySpec request = restClient.post().uri(method).body(body);
        Optional<Boolean> done = call(() -> deliver(request));
        return done.isPresent();
    }

    /** Zła treść, nieznany czat, zablokowany bot: ponowienie skończyłoby się tak samo. */
    private static boolean deliver(RestClient.RequestBodySpec request) {

        try {

            request.retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Forbidden ex) {

            log.error("Telegram odrzucił wiadomość: {}", ex.getResponseBodyAsString());
        }
        return true;
    }

    /** @return pusto, gdy Telegram nie odpowiada albo jeszcze trwa przerwa po takim błędzie */
    private <T> Optional<T> call(Supplier<T> request) {

        if (isSilent()) {

            return Optional.empty();
        }
        try {

            return Optional.of(request.get());
        } catch (RestClientException ex) {

            silentUntil = clock.instant().plus(SILENCE_AFTER_ERROR);
            // sam wyjątek zawiera adres zapytania, a w adresie Bot API jest token
            Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
            log.warn("Telegram nie odpowiada, następna próba za pół minuty: {}", cause.toString());
            return Optional.empty();
        }
    }

    private boolean isSilent() {

        Instant now = clock.instant();
        return !properties.isComplete() || now.isBefore(silentUntil);
    }

    private record Updates(List<TelegramUpdate> result) {
    }
}
