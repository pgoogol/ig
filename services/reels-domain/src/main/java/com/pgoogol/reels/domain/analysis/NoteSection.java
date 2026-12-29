package com.pgoogol.reels.domain.analysis;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * @param numbered czy liczy się kolejność, jak w krokach przepisu albo planie dnia
 */
public record NoteSection(String heading, boolean numbered, List<String> items) {

    public NoteSection {

        Objects.requireNonNull(heading, "heading");
        items = List.copyOf(items);
    }

    /** Każdy punkt w osobnym wierszu, z numerem albo z podanym znakiem na początku. */
    public String toLines(String bullet) {

        return IntStream.range(0, items.size())
            .mapToObj(index -> prefix(index, bullet) + items.get(index))
            .collect(Collectors.joining("\n"));
    }

    private String prefix(int index, String bullet) {

        if (numbered) {

            return "%d. ".formatted(index + 1);
        }
        return bullet;
    }
}
