package com.pgoogol.reels.domain.render;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Notatka w Markdownie, w jednym układzie dla każdego tematu. Puste części znikają. */
public class MarkdownFormatter {

    public String format(AnalysisResult result, Shortcode shortcode) {

        List<NoteSection> sections = new ArrayList<>(result.sections());
        sections.add(new NoteSection("Czego brakuje", false, result.missingInfo()));
        List<String> blocks = new ArrayList<>();
        blocks.add("# " + result.title());
        blocks.add(result.summary());
        sections.stream().map(MarkdownFormatter::render).forEach(blocks::add);
        blocks.add("[Rolka na Instagramie](%s)".formatted(shortcode.url()));
        return blocks.stream()
            .filter(block -> !block.isEmpty())
            .collect(Collectors.joining("\n\n", "", "\n"));
    }

    private static String render(NoteSection section) {

        List<String> items = section.items();
        if (items.isEmpty()) {

            return "";
        }
        String heading = "## " + section.heading() + "\n\n";
        if (section.numbered()) {

            return heading + numbered(items);
        }
        return heading + bullets(items);
    }

    private static String bullets(List<String> items) {

        return items.stream().map("- "::concat).collect(Collectors.joining("\n"));
    }

    private static String numbered(List<String> items) {

        return IntStream.range(0, items.size())
            .mapToObj(index -> "%d. %s".formatted(index + 1, items.get(index)))
            .collect(Collectors.joining("\n"));
    }
}
