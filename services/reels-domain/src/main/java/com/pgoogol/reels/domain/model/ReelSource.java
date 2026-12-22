package com.pgoogol.reels.domain.model;

/** Skąd przyszedł link. */
public enum ReelSource {

    TELEGRAM,
    META_EXPORT,
    CHROME_EXT,

    /** REST bez rozszerzenia: widok webowy albo konsola. */
    API;

    /** Zaległe rolki z importu ustępują miejsca tym, na które ktoś czeka. */
    public boolean isBacklog() {

        return this == META_EXPORT;
    }
}
