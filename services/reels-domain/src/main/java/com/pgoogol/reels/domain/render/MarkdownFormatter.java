package com.pgoogol.reels.domain.render;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.ArrayList;
import java.util.List;

/** Notatka w Markdownie, w jednym układzie dla każdego tematu. */
public class MarkdownFormatter {

    public String format(AnalysisResult result, Shortcode shortcode) {

        List<NoteSection> sections = result.visibleSections();
        List<String> blocks = new ArrayList<>();
        blocks.add("# " + result.title());
        blocks.add(result.summary());
        sections.stream().map(MarkdownFormatter::render).forEach(blocks::add);
        blocks.add("[Rolka na Instagramie](%s)".formatted(shortcode.url()));
        return String.join("\n\n", blocks) + "\n";
    }

    private static String render(NoteSection section) {

        String lines = section.toLines("- ");
        return "## %s\n\n%s".formatted(section.heading(), lines);
    }
}
