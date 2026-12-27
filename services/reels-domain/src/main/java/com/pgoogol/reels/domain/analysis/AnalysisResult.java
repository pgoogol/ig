package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Objects;

/**
 * Notatka z rolki, taka sama dla każdego tematu. Sekcje dobiera do treści model, więc
 * nowy temat nie wymaga zmiany w kodzie.
 *
 * @param type        czym jest materiał, np. Przepis albo Podróże; nazwę nadaje model
 * @param missingInfo czego rolka nie podaje, np. ilości sosu albo ceny biletu
 * @param confidence  od 0 do 1, według samego modelu
 */
public record AnalysisResult(String type, String title, String summary,
                             List<NoteSection> sections, List<String> missingInfo,
                             List<String> tags, double confidence) {

    public AnalysisResult {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(summary, "summary");
        sections = List.copyOf(sections);
        missingInfo = List.copyOf(missingInfo);
        tags = List.copyOf(tags);
    }
}
