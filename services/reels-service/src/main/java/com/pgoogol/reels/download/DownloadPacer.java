package com.pgoogol.reels.download;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Pilnuje odstępu między pobraniami, żeby Instagram nie uznał nas za robota. */
@Component
@RequiredArgsConstructor
public class DownloadPacer {

    private final DownloadProperties properties;
    private final Clock clock;

    private volatile Instant nextStart = Instant.MIN;

    public boolean isReady() {

        Instant now = clock.instant();
        return !now.isBefore(nextStart);
    }

    public void startBreak() {

        Duration minGap = properties.minGap();
        Duration pause = minGap.plus(randomJitter());
        Instant now = clock.instant();
        nextStart = now.plus(pause);
    }

    private Duration randomJitter() {

        Duration maxJitter = properties.maxJitter();
        long maxMillis = maxJitter.toMillis();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        long millis = random.nextLong(maxMillis + 1);
        return Duration.ofMillis(millis);
    }
}
