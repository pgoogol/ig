package com.pgoogol.reels.ingest;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.model.ReelSource;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Przyjmuje linki w postaci tekstu. Każdy idzie w osobnej transakcji, więc zły
 * link albo błąd przy jednym nie cofa pozostałych.
 */
@Service
@RequiredArgsConstructor
public class LinkSubmissionService {

    private final ShortcodeParser shortcodeParser;
    private final ReelIngestService reelIngestService;

    public List<LinkSubmission> submitAll(List<String> links, ReelSource source,
                                          @Nullable String collection, @Nullable Long chatId) {

        return links.stream()
            .map(link -> submit(link, source, collection, chatId))
            .toList();
    }

    private LinkSubmission submit(String link, ReelSource source, @Nullable String collection,
                                  @Nullable Long chatId) {

        Optional<Shortcode> parsed = shortcodeParser.parse(link);
        if (parsed.isEmpty()) {

            return new LinkSubmission(link, null, new SubmitResult.InvalidLink());
        }
        Shortcode shortcode = parsed.get();
        SubmitResult result = reelIngestService.submit(shortcode, source, collection, chatId);
        return new LinkSubmission(link, shortcode, result);
    }
}
