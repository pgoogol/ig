package com.pgoogol.reels.api.filter;

import java.util.List;

public record FiltersResponse(List<String> contentTypes, List<String> collections) {
}
