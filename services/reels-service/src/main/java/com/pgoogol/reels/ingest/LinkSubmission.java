package com.pgoogol.reels.ingest;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import org.jspecify.annotations.Nullable;

/**
 * @param link      tekst w takiej postaci, w jakiej przyszedł
 * @param shortcode pusty, gdy w tekście nie ma linku do rolki
 */
public record LinkSubmission(String link, @Nullable Shortcode shortcode, SubmitResult result) {
}
