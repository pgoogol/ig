package com.pgoogol.reels.download.ytdlp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Failure;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Komunikaty z yt-dlp 2026.12.12, zebrane z uruchomień albo z jego kodu. */
class YtDlpErrorClassifierTest {

    private static final String WARNING =
        "WARNING: [Instagram] DehZj9wggt0: No CSRF token set by Instagram API\n";

    private final YtDlpErrorClassifier classifier = new YtDlpErrorClassifier();

    static Stream<Arguments> messagesFromYtDlp() {

        return Stream.of(
            argumentSet("zdjęcie", NoVideo.class, """
                ERROR: [Instagram] BqvsDleB3lV: There is no video in this post"""),
            argumentSet("karuzela ze zdjęciem na początku", NoVideo.class, """
                ERROR: [Instagram] BoHkn14nbfJ: No video formats found!; please report this \
                issue on  https://github.com/yt-dlp/yt-dlp/issues?q= , filling out the template"""),
            argumentSet("usunięta rolka", EmptyResponse.class, """
                ERROR: [Instagram] AAAAAAAAAAA: Instagram sent an empty media response. Check if \
                this post is accessible in your browser without being logged-in. If it is not, \
                then use --cookies-from-browser or --cookies for the authentication"""),
            argumentSet("treść od 18 lat", Unavailable.class, """
                ERROR: [Instagram] DehZj9wggt0: Restricted Video: You must be 18 years old or \
                over to see this video. Use --cookies for the authentication"""),
            argumentSet("konto prywatne", Unavailable.class, """
                ERROR: [Instagram] DehZj9wggt0: This content is only available for registered \
                users who follow this account. Use --cookies for the authentication"""),
            argumentSet("przekierowanie do logowania", Blocked.class, """
                ERROR: [Instagram] DehZj9wggt0: The webpage request was redirected to the login \
                page. You have exceeded the rate-limit for accessing posts anonymously. Use \
                --cookies for the authentication"""),
            argumentSet("limit zapytań", Blocked.class, """
                ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: HTTP Error 429: Too \
                Many Requests (caused by <HTTPError 429: Too Many Requests>)"""),
            argumentSet("wyłączone proxy", Misconfigured.class, """
                ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: Failed to perform, \
                curl: (7) Failed to connect to www.instagram.com:443 over proxy 127.0.0.1 after 0 \
                ms: Could not connect to server. See https://curl.se/libcurl/c/libcurl-errors.html"""),
            argumentSet("nieznany adres proxy", Misconfigured.class, """
                ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: Failed to perform, \
                curl: (5) Could not resolve proxy: nie-ma-takiego (Domain name not found)."""),
            argumentSet("pełny dysk", Misconfigured.class, """
                ERROR: unable to write data: [Errno 28] No space left on device"""),
            argumentSet("zła opcja", Misconfigured.class, """
                Usage: yt-dlp [OPTIONS] URL [URL...]

                yt-dlp: error: no such option: --zla-opcja"""),
            argumentSet("przekroczony czas połączenia", Transient.class, """
                ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: Failed to perform, \
                curl: (28) Resolving timed out after 2 milliseconds."""),
            argumentSet("błąd serwera", Transient.class, """
                ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: HTTP Error 502: Bad \
                Gateway (caused by <HTTPError 502: Bad Gateway>)"""),
            argumentSet("coś nowego", Transient.class, """
                ERROR: [Instagram] DehZj9wggt0: Something nobody has seen before"""));
    }

    @ParameterizedTest
    @DisplayName("komunikat yt-dlp trafia do właściwej grupy")
    @MethodSource("messagesFromYtDlp")
    void classify_whenMessageIsKnown_returnsMatchingFailure(Class<? extends Failure> expected,
                                                            String error) {

        // when
        Failure failure = classifier.classify(failed(error));

        // then
        assertThat(failure).isInstanceOf(expected);
        assertThat(failure.reason()).isNotBlank();
    }

    @Test
    @DisplayName("powód jest czytelny: bez prośby o zgłoszenie błędu i bez odsyłaczy")
    void classify_whenMessageHasBoilerplate_removesIt() {

        // given
        ProcessOutput output = failed("""
            ERROR: [Instagram] DehZj9wggt0: Unable to download webpage: HTTP Error 502: Bad \
            Gateway (caused by <HTTPError 502: Bad Gateway>); please report this issue on  \
            https://github.com/yt-dlp/yt-dlp/issues?q=""");

        // when
        Failure failure = classifier.classify(output);

        // then
        assertThat(failure.reason()).isEqualTo("""
            Pobieranie się nie udało: Unable to download webpage: HTTP Error 502: Bad Gateway""");
    }

    @Test
    @DisplayName("proces zabity po limicie czasu to błąd chwilowy")
    void classify_whenProcessTimedOut_returnsTransient() {

        // when / then
        assertThat(classifier.classify(ProcessOutput.afterTimeout()))
            .isEqualTo(new Transient("Pobieranie trwało zbyt długo"));
    }

    @Test
    @DisplayName("brak treści błędu też daje powód")
    void classify_whenStderrIsEmpty_returnsTransient() {

        // when / then
        assertThat(classifier.classify(new ProcessOutput(1, "", "", false)))
            .isEqualTo(new Transient("Pobieranie się nie udało: yt-dlp nie podał powodu"));
    }

    private static ProcessOutput failed(String error) {

        return new ProcessOutput(1, "", WARNING + error, false);
    }
}
