package com.pgoogol.reels.domain.port;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.ingest.Shortcode;

public interface VideoDownloader {

    /** Spodziewane niepowodzenia wracają jako {@link DownloadResult.Failure}, nie jako wyjątki. */
    DownloadResult download(Shortcode shortcode);
}
