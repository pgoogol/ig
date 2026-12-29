package com.pgoogol.reels.api.reel;

import java.util.List;

public record NoteResponse(
    String title,
    String summary,
    List<SectionResponse> sections,
    List<String> missingInfo,
    List<String> tags) {
}
