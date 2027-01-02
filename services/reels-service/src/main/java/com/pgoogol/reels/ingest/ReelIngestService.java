package com.pgoogol.reels.ingest;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.SubmitResult;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.VideoLibrary;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Przyjmuje rolkę, na którą ktoś czeka: z bota, ze strony albo z rozszerzenia. Zaległe dodaje
 * {@link ReelImportService}.
 */
@Service
@RequiredArgsConstructor
public class ReelIngestService {

    private final ReelRepository reelRepository;
    private final VideoLibrary videoLibrary;
    private final Clock clock;

    /** Odpowiedź zależy tylko od tego, w jakim stanie rolka jest teraz. */
    @Transactional
    public SubmitResult submit(Shortcode shortcode, ReelSource source,
                               @Nullable String collection, @Nullable Long chatId) {

        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        reelRepository.insertIfAbsent(id, shortcode.value(), shortcode.url(), source.name(),
            collection, chatId, now);
        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        boolean failed = Objects.equals(reel.getStatus(), ReelStatus.FAILED);
        if (failed) {

            WorkerStep step = firstStep(reel);
            reel.startOver(step, now);
        }
        reel.join(collection, chatId, now);
        return describe(reel, now);
    }

    /** Filmu, który już mamy, nie pobieramy drugi raz. Mógł też zniknąć z Instagrama. */
    private WorkerStep firstStep(Reel reel) {

        boolean hasVideo = Optional.ofNullable(reel.getVideoPath())
            .flatMap(videoLibrary::find)
            .isPresent();
        if (hasVideo) {

            return WorkerStep.ANALYSIS;
        }
        return WorkerStep.DOWNLOAD;
    }

    private SubmitResult describe(Reel reel, Instant now) {

        return switch (reel.getStatus()) {

            case NEW -> {

                long position = reelRepository.positionInQueue(reel.getShortcode(), now);
                yield new SubmitResult.Queued(position);
            }
            case ANALYZED -> new SubmitResult.AlreadyAnalyzed();
            default -> new SubmitResult.InProgress();
        };
    }
}
