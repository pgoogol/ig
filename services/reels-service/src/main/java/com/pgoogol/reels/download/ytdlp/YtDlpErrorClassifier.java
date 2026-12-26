package com.pgoogol.reels.download.ytdlp;

import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Failure;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Tłumaczy komunikaty yt-dlp na wynik pobrania. Kody błędów yt-dlp nic nie mówią,
 * zostaje treść, więc po każdej zmianie jego wersji trzeba sprawdzić ten test.
 */
@Component
public class YtDlpErrorClassifier {

    private static final int MAX_DETAIL_LENGTH = 200;

    /** {@code ERROR: [Instagram] DehZj9wggt0: treść} */
    private static final Pattern ERROR_LINE =
        Pattern.compile("^(?:ERROR|yt-dlp: error): (?:\\[[^]]+] [^:\\s]+: )?(.+)$",
            Pattern.MULTILINE);

    /** Prośba o zgłoszenie błędu i odsyłacze, które yt-dlp dokleja do treści. */
    private static final Pattern BOILERPLATE =
        Pattern.compile("(?:[;,] please report this issue| See\\s+https?:| \\(caused by ).*$");

    /** Kolejność ma znaczenie: wygrywa pierwsza pasująca reguła. */
    private static final List<Rule> RULES = List.of(
        new Rule("No space left on device|Permission denied|Read-only file system",
            detail -> new Misconfigured("Nie da się zapisać filmu: " + detail)),
        new Rule("no such option|ffmpeg is not installed|cookies file",
            detail -> new Misconfigured("Zła konfiguracja yt-dlp: " + detail)),
        // 5: nieznany adres proxy, 6: nieznany serwer, 7: brak połączenia, 97: błąd proxy
        new Rule("curl: \\((?:5|6|7|97)\\)|Unable to connect to proxy",
            detail -> new Misconfigured("Brak połączenia z siecią albo z proxy: " + detail)),
        new Rule("There is no video in this post|No video formats found",
            detail -> new NoVideo("W tym poście nie ma filmu")),
        new Rule("Restricted Video|only available for registered users",
            detail -> new Unavailable("Instagram pokazuje tę rolkę tylko wybranym: " + detail)),
        new Rule("redirected to the login page|exceeded the rate-limit|HTTP Error 429",
            detail -> new Blocked("Instagram ograniczył pobieranie bez logowania")),
        new Rule("empty media response",
            detail -> new EmptyResponse(
                "Instagram nie odesłał rolki: została usunięta albo blokuje pobieranie")));

    public Failure classify(ProcessOutput output) {

        if (output.timedOut()) {

            return new Transient("Pobieranie trwało zbyt długo");
        }
        String stderr = output.stderr();
        String detail = detail(stderr);
        return RULES.stream()
            .filter(rule -> rule.matches(stderr))
            .findFirst()
            .map(rule -> rule.toFailure(detail))
            .orElseGet(() -> new Transient("Pobieranie się nie udało: " + detail));
    }

    private static String detail(String stderr) {

        Matcher matcher = ERROR_LINE.matcher(stderr);
        if (!matcher.find()) {

            return "yt-dlp nie podał powodu";
        }
        String message = matcher.group(1);
        Matcher boilerplate = BOILERPLATE.matcher(message);
        String cleaned = boilerplate.replaceFirst("");
        int length = Math.min(cleaned.length(), MAX_DETAIL_LENGTH);
        return cleaned.substring(0, length);
    }

    private record Rule(Pattern pattern, Function<String, Failure> failure) {

        Rule(String regex, Function<String, Failure> failure) {

            this(Pattern.compile(regex), failure);
        }

        boolean matches(String stderr) {

            Matcher matcher = pattern.matcher(stderr);
            return matcher.find();
        }

        Failure toFailure(String detail) {

            return failure.apply(detail);
        }
    }
}
