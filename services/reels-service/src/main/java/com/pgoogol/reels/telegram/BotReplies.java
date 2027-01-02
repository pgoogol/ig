package com.pgoogol.reels.telegram;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.ingest.SubmitResult.AlreadyAnalyzed;
import com.pgoogol.reels.domain.ingest.SubmitResult.InProgress;
import com.pgoogol.reels.domain.ingest.SubmitResult.InvalidLink;
import com.pgoogol.reels.domain.ingest.SubmitResult.Queued;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.port.ShareLinkResolver;
import com.pgoogol.reels.ingest.ReelIngestService;
import com.pgoogol.reels.reel.QueueStatus;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.WorkerPause;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Co bot odpowiada na wiadomość z czatu. */
@Component
@RequiredArgsConstructor
public class BotReplies {

    private static final String NO_LINK = """
        Nie widzę tu rolki. Wyślij jej link z Instagrama, a odeślę notatkę.
        Stan kolejki: /status""";

    private static final String STATUS = """
        Do pobrania: %d
        Do analizy: %d
        Pobrane przez ostatnią dobę: %d""";

    private final ShareLinkResolver shareLinkResolver;
    private final ShortcodeParser shortcodeParser;
    private final ReelIngestService reelIngestService;
    private final ReelQueue reelQueue;

    public String replyTo(String text, long chatId) {

        if (text.startsWith("/status")) {

            return describeQueue();
        }
        String resolved = shareLinkResolver.resolve(text);
        List<Shortcode> shortcodes = shortcodeParser.parseAll(resolved);
        if (shortcodes.isEmpty()) {

            return NO_LINK;
        }
        return shortcodes.stream()
            .map(shortcode -> submit(shortcode, chatId))
            .collect(Collectors.joining("\n"));
    }

    private String submit(Shortcode shortcode, long chatId) {

        SubmitResult result =
            reelIngestService.submit(shortcode, ReelSource.TELEGRAM, null, chatId);
        return switch (result) {

            case Queued(long position) -> "Przyjęte, w kolejce: " + position;
            case InProgress _ -> "Ta rolka już się przetwarza";
            case AlreadyAnalyzed _ -> "Ta notatka już jest, zaraz ją wyślę";
            case InvalidLink _ -> NO_LINK;
        };
    }

    private String describeQueue() {

        QueueStatus status = reelQueue.getStatus();
        String counts = STATUS.formatted(status.toDownload(), status.toAnalyze(),
            status.downloadedLastDay());
        Stream<String> pauses = status.pauses().stream().map(BotReplies::describe);
        return Stream.concat(Stream.of(counts), pauses).collect(Collectors.joining("\n"));
    }

    private static String describe(WorkerPause pause) {

        WorkerStep step = pause.getWorker();
        return "%s stoi. Powód: %s".formatted(step.label(), pause.getReason());
    }
}
