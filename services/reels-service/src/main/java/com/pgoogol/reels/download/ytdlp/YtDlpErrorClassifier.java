package com.pgoogol.reels.download.ytdlp;

import com.pgoogol.reels.domain.download.DownloadOutcome;
import com.pgoogol.reels.domain.download.DownloadOutcome.Outage;
import com.pgoogol.reels.domain.download.DownloadOutcome.Transient;
import com.pgoogol.reels.domain.download.DownloadOutcome.Unavailable;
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

    /**
     * Prośba o zgłoszenie błędu, odsyłacze i czas, które yt-dlp dokleja do treści. Czas jest przy
     * każdej próbie inny, a nowy powód przerwy to nowy alarm.
     */
    private static final Pattern BOILERPLATE = Pattern.compile("""
        (?:[;,] please report this issue| See\\s+https?:| \\(caused by ).*$\
        | after \\d+ (?:ms|milliseconds)""");

    /** Kolejność ma znaczenie: wygrywa pierwsza pasująca reguła. */
    private static final List<Rule> RULES = List.of(
        new Rule("No space left on device|Permission denied|Read-only file system",
            detail -> new Outage("Nie da się zapisać filmu: " + detail)),
        new Rule("no such option|ffmpeg is not installed|cookies file",
            detail -> new Outage("Zła konfiguracja yt-dlp: " + detail)),
        // 5: nieznany adres proxy, 6: nieznany serwer, 7: brak połączenia, 97: błąd proxy
        new Rule("curl: \\((?:5|6|7|97)\\)|Unable to connect to proxy",
            detail -> new Outage("Brak połączenia z siecią albo z proxy: " + detail)),
        new Rule("There is no video in this post|No video formats found",
            detail -> new Unavailable("W tym poście nie ma filmu")),
        new Rule("Restricted Video|only available for registered users",
            detail -> new Unavailable("Instagram pokazuje tę rolkę tylko wybranym: " + detail)),
        new Rule("redirected to the login page|exceeded the rate-limit|HTTP Error 429",
            detail -> new Transient("Instagram ograniczył pobieranie bez logowania")),
        new Rule("empty media response",
            detail -> new Transient(
                "Instagram nie odesłał rolki: została usunięta albo blokuje pobieranie")));

    public DownloadOutcome classify(ProcessOutput output) {

        if (output.timedOut()) {

            return new Transient("Pobieranie trwało zbyt długo");
        }
        String stderr = output.stderr();
        String detail = detail(stderr);
        return RULES.stream()
            .filter(rule -> rule.matches(stderr))
            .findFirst()
            .map(rule -> rule.toOutcome(detail))
            .orElseGet(() -> new Transient("Pobieranie się nie udało: " + detail));
    }

    private static String detail(String stderr) {

        Matcher matcher = ERROR_LINE.matcher(stderr);
        if (!matcher.find()) {

            return "yt-dlp nie podał powodu";
        }
        String message = matcher.group(1);
        Matcher boilerplate = BOILERPLATE.matcher(message);
        String cleaned = boilerplate.replaceAll("");
        int length = Math.min(cleaned.length(), MAX_DETAIL_LENGTH);
        return cleaned.substring(0, length);
    }

    private record Rule(Pattern pattern, Function<String, DownloadOutcome> outcome) {

        Rule(String regex, Function<String, DownloadOutcome> outcome) {

            this(Pattern.compile(regex), outcome);
        }

        boolean matches(String stderr) {

            Matcher matcher = pattern.matcher(stderr);
            return matcher.find();
        }

        DownloadOutcome toOutcome(String detail) {

            return outcome.apply(detail);
        }
    }
}
