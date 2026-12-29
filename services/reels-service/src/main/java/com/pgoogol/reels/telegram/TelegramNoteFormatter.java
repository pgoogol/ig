package com.pgoogol.reels.telegram;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import com.pgoogol.reels.domain.ingest.Shortcode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Notatka na czat. Zbyt długa wychodzi w kilku wiadomościach, podzielona między sekcjami. */
@Component
public class TelegramNoteFormatter {

    /** Telegram nie liczy znaczników, więc podział wypada najwyżej trochę za wcześnie. */
    private static final int MAX_LENGTH = 4096;

    public List<String> format(AnalysisResult note, Shortcode shortcode) {

        List<NoteSection> sections = note.visibleSections();
        List<String> blocks = new ArrayList<>();
        blocks.add(bold(note.title()));
        blocks.add(escape(note.summary()));
        sections.stream().map(TelegramNoteFormatter::render).forEach(blocks::add);
        blocks.add(shortcode.url());
        List<String> fitting = blocks.stream().flatMap(TelegramNoteFormatter::split).toList();
        return pack(fitting, "\n\n");
    }

    private static String render(NoteSection section) {

        String lines = section.toLines("• ");
        return bold(section.heading()) + "\n" + escape(lines);
    }

    private static String bold(String text) {

        return "<b>%s</b>".formatted(escape(text));
    }

    private static String escape(String text) {

        return HtmlUtils.htmlEscape(text, "UTF-8");
    }

    /** Sekcja dłuższa niż cała wiadomość dzieli się między punktami. */
    private static Stream<String> split(String block) {

        List<String> lines = block.lines().toList();
        List<String> parts = pack(lines, "\n");
        return parts.stream();
    }

    private static List<String> pack(List<String> parts, String separator) {

        List<String> packed = new ArrayList<>();
        parts.forEach(part -> append(packed, part, separator));
        return packed;
    }

    private static void append(List<String> packed, String part, String separator) {

        boolean fits = !packed.isEmpty()
            && packed.getLast().length() + separator.length() + part.length() <= MAX_LENGTH;
        if (!fits) {

            packed.add(part);
            return;
        }
        String last = packed.removeLast();
        packed.add(last + separator + part);
    }
}
