package com.pgoogol.reels.domain.port;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome;
import com.pgoogol.reels.domain.analysis.AnalysisRequest;

public interface ContentAnalyzer {

    /** Niepowodzenie wraca jako wynik. Wyjątek oznacza tylko, że aplikacja się zamyka. */
    AnalysisOutcome analyze(AnalysisRequest request);
}
