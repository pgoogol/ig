package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.reel.Reel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ReelApiMapper {

    @Mapping(target = "contentType", source = "analysis.contentType")
    ReelSummaryResponse toSummary(Reel reel);

    @Mapping(target = "contentType", source = "analysis.contentType")
    ReelResponse toResponse(Reel reel);
}
