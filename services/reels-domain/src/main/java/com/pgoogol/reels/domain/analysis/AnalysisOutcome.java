package com.pgoogol.reels.domain.analysis;

/**
 * Osobny typ ma tylko to, po czym dzieje się coś innego. {@code reason} trafia do
 * użytkownika, więc jest zdaniem po polsku.
 */
public sealed interface AnalysisOutcome {

    /** Model i wersja promptu mówią później, które notatki warto zrobić od nowa. */
    record Analyzed(AnalysisResult result, String model, String promptVersion)
        implements AnalysisOutcome {
    }

    /**
     * Później może się udać: przeciążenie, limit zapytań na minutę albo odpowiedź
     * niezgodna ze schematem.
     */
    record Transient(String reason) implements AnalysisOutcome {
    }

    /** Zawiniło otoczenie, a nie rolka: dzienny limit, klucz, nazwa modelu albo sieć. */
    record ServiceUnavailable(String reason) implements AnalysisOutcome {
    }
}
