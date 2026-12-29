package com.pgoogol.reels.api.queue;

import com.pgoogol.reels.reel.QueueStatus;
import com.pgoogol.reels.reel.ReelQueue;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reels/api/v1/queue")
@RequiredArgsConstructor
public class QueueController {

    private final ReelQueue reelQueue;

    @GetMapping
    public QueueResponse get() {

        QueueStatus status = reelQueue.getStatus();
        return QueueResponse.of(status);
    }
}
