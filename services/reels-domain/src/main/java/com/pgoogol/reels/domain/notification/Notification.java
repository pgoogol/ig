package com.pgoogol.reels.domain.notification;

import com.pgoogol.reels.domain.analysis.AnalysisResult;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;

/** To, czego użytkownik ma się dowiedzieć na czacie. */
public sealed interface Notification {

    record NoteReady(Shortcode shortcode, AnalysisResult note) implements Notification {
    }

    record ReelFailed(Shortcode shortcode, String reason) implements Notification {
    }

    /** Następna próba jest dopiero za dobę. */
    record ReelDelayed(Shortcode shortcode, String reason) implements Notification {
    }

    /** Stoi cały krok, więc żadna rolka go nie przejdzie, dopóki przyczyna nie minie. */
    record StepPaused(WorkerStep step, String reason) implements Notification {
    }
}
