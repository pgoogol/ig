package com.pgoogol.reels.api;

import com.pgoogol.reels.reel.Reel;
import org.mapstruct.Mapper;

/** Encja na DTO z kontraktu. Pole, którego nie da się zmapować, zatrzymuje build. */
@Mapper(componentModel = "spring")
public interface ReelApiMapper {

    ReelSummaryResponse toSummary(Reel reel);

    ReelResponse toResponse(Reel reel);
}
