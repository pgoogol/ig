package com.pgoogol.reels.domain.model;

/**
 * Stan rolki. Pobieranie i analiza mają osobne stany oczekiwania, więc nieudana
 * analiza nie pobiera rolki drugi raz.
 */
public enum ReelStatus {

    NEW,
    DOWNLOADING,
    DOWNLOADED,
    ANALYZING,
    ANALYZED,
    FAILED
}
