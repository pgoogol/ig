package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Optional;

/**
 * @param videoFile    nazwa pliku w katalogu z filmami, bez ścieżki
 * @param collection   nazwa kolekcji z Instagrama, podpowiedź przy wyborze typu
 * @param contentTypes typy, z których wolno wybierać
 */
public record AnalysisRequest(String videoFile, Optional<String> caption,
                              Optional<String> collection, List<ContentType> contentTypes) {

    public boolean allows(String type) {

        return contentTypes.stream().map(ContentType::code).anyMatch(type::equals);
    }
}
