package com.pgoogol.reels.api.filter;

import com.pgoogol.reels.reel.ReelQueryService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reels/api/v1/filters")
@RequiredArgsConstructor
public class FilterController {

    private final ReelQueryService reelQueryService;

    @GetMapping
    public FiltersResponse get() {

        List<String> contentTypes = reelQueryService.getContentTypes();
        List<String> collections = reelQueryService.getCollections();
        return new FiltersResponse(contentTypes, collections);
    }
}
