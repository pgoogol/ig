package com.pgoogol.reels.ingest;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.port.ShareLinkResolver;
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

    private final ShareLinkResolver shareLinkResolver;
    private final ShortcodeParser shortcodeParser;
    private final ReelIngestService reelIngestService;

    public List<LinkSubmission> submitAll(List<String> links, ReelSource source,
                                          @Nullable String collection) {

        return links.stream()
            .map(link -> submit(link, source, collection))
            .toList();
    }

    private LinkSubmission submit(String link, ReelSource source, @Nullable String collection) {

        String resolved = shareLinkResolver.resolve(link);
        Optional<Shortcode> parsed = shortcodeParser.parse(resolved);
        if (parsed.isEmpty()) {

            return new LinkSubmission(link, null, new SubmitResult.InvalidLink());
        }
        Shortcode shortcode = parsed.get();
        SubmitResult result = reelIngestService.submit(shortcode, source, collection, null);
        return new LinkSubmission(link, shortcode, result);
    }
}
