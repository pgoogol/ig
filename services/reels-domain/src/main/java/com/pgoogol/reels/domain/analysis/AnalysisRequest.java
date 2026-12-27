package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Optional;

/**
 * @param videoFile  nazwa pliku w katalogu z filmami, bez ścieżki
 * @param collection nazwa kolekcji z Instagrama, podpowiedź przy wyborze typu
 * @param knownTypes typy wcześniejszych rolek, żeby podobne materiały dostały tę samą nazwę
 */
public record AnalysisRequest(String videoFile, Optional<String> caption,
                              Optional<String> collection, List<String> knownTypes) {
}
