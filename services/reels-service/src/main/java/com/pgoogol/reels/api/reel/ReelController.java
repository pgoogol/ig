package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.api.PageResponse;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.ingest.LinkSubmission;
import com.pgoogol.reels.ingest.LinkSubmissionService;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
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
        @RequestParam(required = false) String type,
        @RequestParam(required = false) String collection,
        @RequestParam(required = false) ReelStatus status,
        @RequestParam(required = false) ReelSource source,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        Page<Reel> reels = reelQueryService.search(type, collection, status, source, page, size);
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
}
