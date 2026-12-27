package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.analysis.AnalysisResult;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Notatka i to, czym powstała. Typ stoi też w osobnej kolumnie, bo po nim filtrujemy listę. */
@Embeddable
public class ReelAnalysis {

    @Column(name = "content_type")
    private String contentType;

    @JdbcTypeCode(SqlTypes.JSON)
    private AnalysisResult result;

    @Column(name = "analysis_model")
    private String model;

    @Column(name = "prompt_version")
    private String promptVersion;

    protected ReelAnalysis() {

    }

    ReelAnalysis(Analyzed analyzed) {

        result = analyzed.result();
        contentType = result.type();
        model = analyzed.model();
        promptVersion = analyzed.promptVersion();
    }

    public String getContentType() {

        return contentType;
    }

    public AnalysisResult getResult() {

        return result;
    }

    public String getModel() {

        return model;
    }

    public String getPromptVersion() {

        return promptVersion;
    }
}
