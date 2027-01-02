package com.pgoogol.reels.ingest.instagram;

import com.pgoogol.reels.domain.port.ShareLinkResolver;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Objects;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Link z przycisku „Udostępnij" ma własny kod, więc rolkę zna tylko Instagram. Odpowiada na taki
 * adres przekierowaniem, także bez logowania.
 */
@Slf4j
@Component
public class InstagramShareLinkResolver implements ShareLinkResolver {

    private static final Pattern SHARE_LINK = Pattern.compile("""
        (?<![\\w.-])(?:https?://)?(?:www\\.|m\\.)?instagram\\.com\
        (?<path>/share/(?:[a-z]+/)?[A-Za-z0-9_-]+)""", Pattern.CASE_INSENSITIVE);

    /** Krótko, bo ktoś czeka na odpowiedź. */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;

    public InstagramShareLinkResolver(@Value("${reels.instagram-url}") String instagramUrl) {

        // sam adres z przekierowania jest odpowiedzią, więc nikt za nim nie idzie
        HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(TIMEOUT)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(TIMEOUT);
        restClient = RestClient.builder()
            .baseUrl(instagramUrl)
            .requestFactory(requestFactory)
            .build();
    }

    @Override
    public String resolve(String text) {

        Matcher matcher = SHARE_LINK.matcher(text);
        return matcher.replaceAll(link -> Matcher.quoteReplacement(targetOf(link)));
    }

    private String targetOf(MatchResult link) {

        String shareLink = link.group();
        try {

            ResponseEntity<Void> answer =
                restClient.get().uri(link.group("path")).retrieve().toBodilessEntity();
            String target = answer.getHeaders().getFirst(HttpHeaders.LOCATION);
            return Objects.requireNonNullElse(target, shareLink);
        } catch (RestClientException ex) {

            log.warn("Nie wiem, dokąd prowadzi {}: {}", shareLink, ex.getMessage());
            return shareLink;
        }
    }
}
