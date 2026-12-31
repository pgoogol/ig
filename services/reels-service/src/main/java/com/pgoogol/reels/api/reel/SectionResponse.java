package com.pgoogol.reels.api.reel;

import java.util.List;

public record SectionResponse(String heading, boolean numbered, List<String> items) {
}
