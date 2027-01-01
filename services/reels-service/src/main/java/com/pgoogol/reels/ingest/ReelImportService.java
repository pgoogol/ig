package com.pgoogol.reels.ingest;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.ingest.ShortcodeParser;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/**
 * Dodaje zaległe rolki. Znanych nie rusza, także nieudanych: inaczej każdy kolejny import
 * pobierałby od nowa wszystkie usunięte.
 */
@Service
@RequiredArgsConstructor
public class ReelImportService {

    private final ShortcodeParser shortcodeParser;
    private final ReelRepository reelRepository;
    private final Clock clock;

    /**
     * @param dryRun tylko policz, bez zapisu
     * @return ile rolek przybyło
     */
    @Transactional
    public int importAll(List<SavedReel> reels, boolean dryRun) {

        int added = reels.stream().mapToInt(this::addIfNew).sum();
        if (dryRun) {

            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
        return added;
    }

    private int addIfNew(SavedReel reel) {

        Optional<Shortcode> parsed = shortcodeParser.parse(reel.url());
        return parsed.map(shortcode -> insert(shortcode, reel.collection())).orElse(0);
    }

    /** Każda rolka ma własny czas, bo po nim kolejka zachowuje kolejność z importu. */
    private int insert(Shortcode shortcode, @Nullable String collection) {

        UUID id = UUID.randomUUID();
        Instant now = clock.instant();
        return reelRepository.insertIfAbsent(id, shortcode.value(), shortcode.url(),
            ReelSource.META_EXPORT.name(), collection, null, now);
    }
}
