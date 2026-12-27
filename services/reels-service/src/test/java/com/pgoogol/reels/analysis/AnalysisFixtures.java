package com.pgoogol.reels.analysis;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.analysis.NoteSection;
import java.util.List;

public final class AnalysisFixtures {

    private AnalysisFixtures() {

    }

    /** Notatka z polskimi znakami i pustą listą, bo na nich zapis do bazy najłatwiej psuje. */
    public static Analyzed note() {

        NoteSection exercises = new NoteSection("Ćwiczenia", true,
            List.of("Wykroki: 3 serie po 12 powtórzeń", "Żabki: 30 sekund"));
        AnalysisResult result = new AnalysisResult("Trening", "Żelazne nogi",
            "Kwadrans bez sprzętu.", List.of(exercises), List.of(), List.of("nogi"), 0.9);
        return new Analyzed(result, "gemini-test", "v1");
    }
}
