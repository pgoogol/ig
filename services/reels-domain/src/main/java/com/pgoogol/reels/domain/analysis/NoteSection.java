package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Objects;

/**
 * @param numbered czy liczy się kolejność, jak w krokach przepisu albo planie dnia
 */
public record NoteSection(String heading, boolean numbered, List<String> items) {

    public NoteSection {

        Objects.requireNonNull(heading, "heading");
        items = List.copyOf(items);
    }
}
