package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.reel.Reel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReelApiMapper {

    @Mapping(target = "contentType", source = "analysis.contentType")
    @Mapping(target = "title", source = "analysis.result.title")
    @Mapping(target = "summary", source = "analysis.result.summary")
    ReelSummaryResponse toSummary(Reel reel);

    @Mapping(target = "contentType", source = "analysis.contentType")
    @Mapping(target = "note", source = "analysis.result")
    ReelResponse toResponse(Reel reel);
}
