package com.pgoogol.reels.api.imports;

import com.pgoogol.reels.ingest.ReelImportService;
import com.pgoogol.reels.ingest.SavedReel;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/reels/api/v1/imports")
@RequiredArgsConstructor
public class ImportController {

    private final ReelImportService reelImportService;

    @PostMapping
    public ImportResponse importReels(@Valid @RequestBody ImportRequest request) {

        List<SavedReel> reels = request.reels();
        int added = reelImportService.importAll(reels);
        return new ImportResponse(added, reels.size() - added);
    }
}
