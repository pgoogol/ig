package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Notatka z rolki, taka sama dla każdego tematu. Sekcje dobiera do treści model, więc
 * nowy temat nie wymaga zmiany w kodzie.
 *
 * @param type        czym jest materiał, np. Przepis albo Podróże; nazwę nadaje model
 * @param missingInfo czego rolka nie podaje, np. ilości sosu albo ceny biletu
 */
public record AnalysisResult(String type, String title, String summary,
                             List<NoteSection> sections, List<String> missingInfo,
                             List<String> tags) {

    public AnalysisResult {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(summary, "summary");
        sections = List.copyOf(sections);
        missingInfo = List.copyOf(missingInfo);
        tags = List.copyOf(tags);
    }

    /** Sekcje do pokazania: puste znikają, a na końcu stoi to, czego w rolce brakuje. */
    public List<NoteSection> visibleSections() {

        NoteSection missing = new NoteSection("Czego brakuje", false, missingInfo);
        return Stream.concat(sections.stream(), Stream.of(missing))
            .filter(section -> !section.items().isEmpty())
            .toList();
    }
}
