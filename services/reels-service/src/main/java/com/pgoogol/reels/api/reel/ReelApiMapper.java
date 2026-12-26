package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.reel.Reel;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ReelApiMapper {

    ReelSummaryResponse toSummary(Reel reel);

    ReelResponse toResponse(Reel reel);
}
