package com.pgoogol.reels.reel;

import java.util.List;

/**
 * @param downloadedLastDay ile rolek pobraliśmy przez ostatnie 24 godziny
 * @param pauses            kroki, które teraz stoją
 */
public record QueueStatus(long toDownload, long toAnalyze, long downloadedLastDay,
                          List<WorkerPause> pauses) {
}
