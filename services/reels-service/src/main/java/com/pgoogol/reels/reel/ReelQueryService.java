package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.render.MarkdownFormatter;
import com.pgoogol.reels.shared.exception.AppException;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReelQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final ReelRepository reelRepository;
    private final MarkdownFormatter markdownFormatter;

    @Transactional(readOnly = true)
    public Page<Reel> search(@Nullable String type, @Nullable String collection,
                             @Nullable ReelStatus status, @Nullable ReelSource source,
                             int page, int size) {

        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        return reelRepository.search(type, collection, status, source, pageRequest);
    }

    @Transactional(readOnly = true)
    public Reel getByShortcode(String shortcode) {

        return reelRepository.findByShortcode(shortcode)
            .orElseThrow(() -> reelNotFound(shortcode));
    }

    @Transactional(readOnly = true)
    public String getMarkdown(String shortcode) {

        Reel reel = getByShortcode(shortcode);
        ReelAnalysis analysis =
            Optional.ofNullable(reel.getAnalysis()).orElseThrow(() -> notAnalyzed(reel));
        return markdownFormatter.format(analysis.getResult(), new Shortcode(shortcode));
    }

    private static AppException notAnalyzed(Reel reel) {

        String message = ExceptionMessageConstants.REEL_NOT_ANALYZED
            .formatted(reel.getShortcode(), reel.getStatus());
        return new AppException(HttpStatus.NOT_FOUND, ErrorCodes.REEL_NOT_ANALYZED, message);
    }

    private static AppException reelNotFound(String shortcode) {

        String message = ExceptionMessageConstants.REEL_NOT_FOUND.formatted(shortcode);
        return new AppException(HttpStatus.NOT_FOUND, ErrorCodes.REEL_NOT_FOUND, message);
    }
}
