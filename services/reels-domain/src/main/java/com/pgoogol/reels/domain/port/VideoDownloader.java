package com.pgoogol.reels.domain.port;

import com.pgoogol.reels.domain.download.DownloadOutcome;
import com.pgoogol.reels.domain.ingest.Shortcode;

public interface VideoDownloader {

    /** Niepowodzenie wraca jako wynik. Wyjątek oznacza tylko, że aplikacja się zamyka. */
    DownloadOutcome download(Shortcode shortcode);
}
