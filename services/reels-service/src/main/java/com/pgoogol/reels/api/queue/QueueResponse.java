package com.pgoogol.reels.api.queue;

import com.pgoogol.reels.reel.QueueStatus;
import java.util.List;

public record QueueResponse(long toDownload, long toAnalyze, long downloadedLastDay,
                            int dailyImportLimit, List<PauseResponse> pauses) {

    public static QueueResponse of(QueueStatus status) {

        List<PauseResponse> pauses = status.pauses().stream().map(PauseResponse::of).toList();
        return new QueueResponse(status.toDownload(), status.toAnalyze(),
            status.downloadedLastDay(), status.dailyImportLimit(), pauses);
    }
}
