package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.WorkerStep;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class StuckReelReleaser {

    private final ReelQueue reelQueue;

    @Scheduled(fixedDelayString = "${reels.queue.release-interval}")
    public void releaseStuck() {

        Arrays.stream(WorkerStep.values()).forEach(this::releaseStuck);
    }

    private void releaseStuck(WorkerStep step) {

        int released = reelQueue.releaseStuck(step);
        if (released > 0) {

            log.warn("Krok {} porzucił rolki, wracają do kolejki: {}", step, released);
        }
    }
}
