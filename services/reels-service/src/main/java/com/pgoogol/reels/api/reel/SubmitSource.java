package com.pgoogol.reels.api.reel;

import com.pgoogol.reels.domain.model.ReelSource;

/** Źródła, które wolno podać przy linku. Bot i import mają własne wejścia. */
public enum SubmitSource {

    CHROME_EXT(ReelSource.CHROME_EXT),
    API(ReelSource.API);

    private final ReelSource reelSource;

    SubmitSource(ReelSource reelSource) {

        this.reelSource = reelSource;
    }

    public ReelSource toReelSource() {

        return reelSource;
    }
}
