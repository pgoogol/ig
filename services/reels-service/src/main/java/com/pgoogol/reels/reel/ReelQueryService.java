package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ContentType;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import com.pgoogol.reels.shared.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Odczyt rolek dla API. */
@Service
@RequiredArgsConstructor
public class ReelQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ReelRepository reelRepository;

    @Transactional(readOnly = true)
    public Page<Reel> search(@Nullable ContentType type, @Nullable String collection,
                             @Nullable ReelStatus status, @Nullable ReelSource source,
                             int page, int size) {

        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        return reelRepository.search(type, collection, status, source, pageRequest);
    }

    @Transactional(readOnly = true)
    public Reel getByShortcode(String shortcode) {

        return reelRepository.findByShortcode(shortcode)
            .orElseThrow(() -> new NotFoundException(ErrorCodes.REEL_NOT_FOUND,
                ExceptionMessageConstants.REEL_NOT_FOUND.formatted(shortcode)));
    }
}
