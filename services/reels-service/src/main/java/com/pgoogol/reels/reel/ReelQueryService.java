package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.render.MarkdownFormatter;
import com.pgoogol.reels.shared.exception.AppException;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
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
    private final VideoLibrary videoLibrary;

    @Transactional(readOnly = true)
    public Page<Reel> search(ReelSearch filters, int page, int size) {

        PageRequest pageRequest = PageRequest.of(page, size, NEWEST_FIRST);
        return reelRepository.search(filters.words(), filters.type(), filters.collection(),
            filters.statuses(), filters.source(), pageRequest);
    }

    @Transactional(readOnly = true)
    public List<String> getContentTypes() {

        return reelRepository.findContentTypes();
    }

    @Transactional(readOnly = true)
    public List<String> getCollections() {

        return reelRepository.findCollections();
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

    @Transactional(readOnly = true)
    public Resource getVideo(String shortcode) {

        Reel reel = getByShortcode(shortcode);
        return Optional.ofNullable(reel.getVideoPath())
            .flatMap(videoLibrary::find)
            .orElseThrow(() -> videoNotFound(shortcode));
    }

    private static AppException videoNotFound(String shortcode) {

        String message = ExceptionMessageConstants.VIDEO_NOT_FOUND.formatted(shortcode);
        return new AppException(HttpStatus.NOT_FOUND, ErrorCodes.VIDEO_NOT_FOUND, message);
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
