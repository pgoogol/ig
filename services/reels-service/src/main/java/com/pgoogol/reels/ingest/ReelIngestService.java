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

    @Transactional
    public SubmitResult submit(Shortcode shortcode, ReelSource source,
                               @Nullable String collection, @Nullable Long chatId) {

        Instant now = clock.instant();
        UUID id = UUID.randomUUID();
        int inserted = reelRepository.insertIfAbsent(id, shortcode.value(), shortcode.url(),
            source.name(), collection, chatId, now);
        if (inserted > 0) {

            return queued(shortcode);
        }
        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        return switch (reel.getStatus()) {

            case ANALYZED -> {

                reel.join(source, collection, chatId, now);
                yield new SubmitResult.AlreadyAnalyzed();
            }
            case FAILED -> {

                WorkerStep step = firstStep(reel);
                reel.requeue(step, source, collection, chatId, now);
                yield joined(reel, shortcode, true);
            }
            case NEW, DOWNLOADING, DOWNLOADED, ANALYZING -> {

                boolean moved = reel.join(source, collection, chatId, now);
                yield joined(reel, shortcode, moved);
            }
        };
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

    private SubmitResult joined(Reel reel, Shortcode shortcode, boolean moved) {

        boolean waitsForDownload = Objects.equals(reel.getStatus(), ReelStatus.NEW);
        boolean hasNewPlace = moved && waitsForDownload;
        if (hasNewPlace) {

            return flushAndQueue(shortcode);
        }
        return new SubmitResult.InProgress();
    }

    /** Pozycję liczy natywne zapytanie, które nie widzi zmian czekających w Hibernate. */
    private SubmitResult flushAndQueue(Shortcode shortcode) {

        reelRepository.flush();
        return queued(shortcode);
    }

    private SubmitResult queued(Shortcode shortcode) {

        Instant now = clock.instant();
        long position = reelRepository.positionInQueue(shortcode.value(), now);
        return new SubmitResult.Queued(position);
    }
}
