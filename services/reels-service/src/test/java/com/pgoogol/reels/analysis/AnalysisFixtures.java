package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.Note;
import com.pgoogol.reels.domain.analysis.NoteSection;
import java.util.List;

public final class AnalysisFixtures {

    private AnalysisFixtures() {

    }

    /** Notatka z polskimi znakami i pustą listą, bo na nich zapis do bazy najłatwiej psuje. */
    public static Analyzed analyzed() {

        NoteSection exercises = new NoteSection("Ćwiczenia", true,
            List.of("Wykroki: 3 serie po 12 powtórzeń", "Żabki: 30 sekund"));
        Note note = new Note("Trening", "Żelazne nogi",
            "Kwadrans bez sprzętu.", List.of(exercises), List.of(), List.of("nogi"));
        return new Analyzed(note, "gemini-test", "v1");
    }
}
