package com.pgoogol.reels.ingest.instagram;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okForContentType;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Odpowiedzi mają kształt nagrany z prawdziwego Instagrama 02.01.2027. */
class InstagramShareLinkResolverTest {

    private static final String REEL =
        "https://www.instagram.com/reel/DehZj9wggt0/?utm_source=ig_web_copy_link";

    @RegisterExtension
    static final WireMockExtension INSTAGRAM = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    private InstagramShareLinkResolver resolver;

    @BeforeEach
    void createResolver() {

        resolver = new InstagramShareLinkResolver(INSTAGRAM.baseUrl());
    }

    @ParameterizedTest
    @DisplayName("link z przycisku „Udostępnij\" zmienia się w adres, na który prowadzi")
    @CsvSource({
        "https://www.instagram.com/share/BAbc_12-X, /share/BAbc_12-X",
        "https://www.instagram.com/share/BAbcdEfGh/, /share/BAbcdEfGh",
        "https://instagram.com/share/reel/BAbc_12-X?igsh=MTIz, /share/reel/BAbc_12-X",
        "www.instagram.com/share/p/BAbc_12-X, /share/p/BAbc_12-X"})
    void resolve_whenLinkIsShared_returnsItsTarget(String link, String path) {

        // given
        INSTAGRAM.stubFor(get(path).willReturn(temporaryRedirect(REEL)));

        // when
        String resolved = resolver.resolve(link);

        // then
        assertThat(resolved).startsWith(REEL);
    }

    @Test
    @DisplayName("reszta wiadomości zostaje, a o zwykłe linki nikt nie pyta Instagrama")
    void resolve_whenTextHasOtherLinks_changesOnlySharedOne() {

        // given
        INSTAGRAM.stubFor(get("/share/BAbc_12-X").willReturn(temporaryRedirect(REEL)));
        String text = """
            Zobacz https://www.instagram.com/share/BAbc_12-X i \
            https://www.instagram.com/reel/AAAAAAAAAAA/""";

        // when
        String resolved = resolver.resolve(text);

        // then
        assertThat(resolved).isEqualTo(
            "Zobacz %s i https://www.instagram.com/reel/AAAAAAAAAAA/".formatted(REEL));
        INSTAGRAM.verify(1, anyRequestedFor(anyUrl()));
    }

    @Test
    @DisplayName("na nieznany kod Instagram odsyła zwykłą stronę, więc link zostaje")
    void resolve_whenInstagramDoesNotRedirect_keepsLink() {

        // given
        INSTAGRAM.stubFor(get(anyUrl()).willReturn(okForContentType("text/html", "<html></html>")));

        // when / then
        assertThat(resolver.resolve("https://www.instagram.com/share/nieMaTakiego"))
            .isEqualTo("https://www.instagram.com/share/nieMaTakiego");
    }

    @Test
    @DisplayName("awaria Instagrama nie wywraca odpowiedzi, link zostaje")
    void resolve_whenInstagramFails_keepsLink() {

        // given
        INSTAGRAM.stubFor(get(anyUrl()).willReturn(serverError()));

        // when / then
        assertThat(resolver.resolve("https://www.instagram.com/share/BAbc_12-X"))
            .isEqualTo("https://www.instagram.com/share/BAbc_12-X");
    }
}
