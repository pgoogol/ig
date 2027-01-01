package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.api.PageResponse;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.ingest.LinkSubmission;
import com.pgoogol.reels.ingest.LinkSubmissionService;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelOrder;
import com.pgoogol.reels.reel.ReelQueryService;
import com.pgoogol.reels.reel.ReelSearch;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reels/api/v1/reels")
@RequiredArgsConstructor
public class ReelController {

    private static final MediaType MP4 = MediaType.parseMediaType("video/mp4");

    private final LinkSubmissionService linkSubmissionService;
    private final ReelQueryService reelQueryService;
    private final ReelApiMapper mapper;

    @PostMapping
    public SubmitReelsResponse submit(@Valid @RequestBody SubmitReelsRequest request) {

        SubmitSource submitSource = request.source();
        ReelSource source = submitSource.toReelSource();
        List<LinkSubmission> submissions = linkSubmissionService.submitAll(request.urls(), source,
            request.collection(), null);
        return SubmitReelsResponse.of(submissions);
    }

    @GetMapping
    public PageResponse<ReelSummaryResponse> list(
        @RequestParam(defaultValue = "") @Size(max = 200) String q,
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String collection,
        @RequestParam(required = false) List<ReelStatus> status,
        @RequestParam(required = false) ReelSource source,
        @RequestParam(defaultValue = "NEWEST") ReelOrder order,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        ReelSearch filters = new ReelSearch(q, type, collection, status, source, order);
        Page<Reel> reels = reelQueryService.search(filters, page, size);
        return PageResponse.of(reels, mapper::toSummary);
    }

    @GetMapping("/{shortcode}")
    public ReelResponse get(@PathVariable String shortcode) {

        Reel reel = reelQueryService.getByShortcode(shortcode);
        return mapper.toResponse(reel);
    }

    @GetMapping(path = "/{shortcode}/markdown", produces = "text/markdown;charset=UTF-8")
    public String getMarkdown(@PathVariable String shortcode) {

        return reelQueryService.getMarkdown(shortcode);
    }

    /** Przewijanie, czyli nagłówek {@code Range}, obsługuje Spring. */
    @GetMapping("/{shortcode}/video")
    public ResponseEntity<Resource> getVideo(@PathVariable String shortcode) {

        Resource video = reelQueryService.getVideo(shortcode);
        CacheControl oneDay = CacheControl.maxAge(Duration.ofDays(1)).cachePrivate();
        return ResponseEntity.ok().contentType(MP4).cacheControl(oneDay).body(video);
    }
}
