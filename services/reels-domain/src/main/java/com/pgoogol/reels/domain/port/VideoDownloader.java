package com.pgoogol.reels.domain.port;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.ingest.Shortcode;

public interface VideoDownloader {

    /** Niepowodzenie wraca jako wynik. Wyjątek oznacza tylko, że aplikacja się zamyka. */
    DownloadResult download(Shortcode shortcode);
}
