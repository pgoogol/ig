package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.analysis.AnalysisOutcome.Analyzed;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Rolka w kolejce i jej wynik. Nowe wiersze wstawia wyłącznie
 * {@link ReelRepository#insertIfAbsent}, bo tylko baza rozstrzyga, kto pierwszy
 * dodał daną rolkę.
 */
@Entity
@Table(name = "reel")
public class Reel {

    @Id
    private UUID id;

    @Version
    @Column(nullable = false)
    private int version;

    @Column(nullable = false, updatable = false)
    private String shortcode;

    @Column(nullable = false, updatable = false)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReelSource source;

    private String collection;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReelStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "last_error")
    private String lastError;

    private String caption;

    private String author;

    @Column(name = "duration_s")
    private Integer durationSeconds;

    @Column(name = "video_path")
    private String videoPath;

    @Column(name = "download_started_at")
    private Instant downloadStartedAt;

    @Column(name = "downloaded_at")
    private Instant downloadedAt;

    @Embedded
    private ReelAnalysis analysis;

    /** Czat, który czeka na wynik. Znika, gdy wynik do niego dotrze. */
    @Column(name = "chat_id")
    private Long chatId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Reel() {

    }

    void claim(WorkerStep step, Instant now) {

        boolean waiting = Objects.equals(status, step.waiting());
        if (!waiting) {

            throw new IllegalStateException("Rolka %s ma stan %s, a krok %s bierze %s"
                .formatted(shortcode, status, step, step.waiting()));
        }
        status = step.working();
        claimedAt = now;
        nextAttemptAt = null;
        updatedAt = now;
        boolean downloading = Objects.equals(step, WorkerStep.DOWNLOAD);
        if (downloading) {

            downloadStartedAt = now;
        }
    }

    public void completeDownload(Downloaded video, Instant now) {

        videoPath = video.fileName();
        author = video.author().orElse(null);
        caption = video.caption().orElse(null);
        Duration duration = video.duration();
        durationSeconds = Math.toIntExact(duration.toSeconds());
        downloadedAt = now;
        attempts = 0;
        moveTo(ReelStatus.DOWNLOADED, null, now);
    }

    public void completeAnalysis(Analyzed analyzed, Instant now) {

        analysis = new ReelAnalysis(analyzed);
        attempts = 0;
        moveTo(ReelStatus.ANALYZED, null, now);
    }

    /** Nieudana próba, po której rolka czeka na swoją porę. */
    public void retryLater(WorkerStep step, String reason, Instant attemptAt, Instant now) {

        returnToQueue(step, reason, now);
        attempts++;
        nextAttemptAt = attemptAt;
    }

    /** Rolka wraca do kolejki bez straty próby, bo to nie ona zawiniła. */
    public void returnToQueue(WorkerStep step, String reason, Instant now) {

        moveTo(step.waiting(), reason, now);
    }

    public void fail(String reason, Instant now) {

        attempts++;
        moveTo(ReelStatus.FAILED, reason, now);
    }

    /** Wspólne zakończenie kroku, udane i nieudane. */
    private void moveTo(ReelStatus next, @Nullable String error, Instant now) {

        status = next;
        lastError = error;
        claimedAt = null;
        updatedAt = now;
    }

    /** Nowe próby, począwszy od podanego kroku. */
    public void requeue(WorkerStep step, ReelSource newSource, @Nullable String newCollection,
                        @Nullable Long newChatId, Instant now) {

        source = newSource;
        chatId = newChatId;
        if (Objects.nonNull(newCollection)) {

            collection = newCollection;
        }
        attempts = 0;
        nextAttemptAt = null;
        moveTo(step.waiting(), null, now);
    }

    /**
     * Dołącza kolejnego nadawcę do rolki, która jest w toku albo ma już notatkę. Zaległa
     * rolka z importu przejmuje jego pierwszeństwo, a ta, która czeka na następną próbę, dostaje
     * ją od razu. Czat dostaje wynik, jeśli rolka nie miała dotąd odbiorcy.
     *
     * @return czy rolka przesunęła się w kolejce
     */
    public boolean join(ReelSource newSource, @Nullable String newCollection,
                        @Nullable Long newChatId, Instant now) {

        boolean promoted = source.isBacklog();
        if (promoted) {

            source = newSource;
        }
        if (Objects.isNull(chatId)) {

            chatId = newChatId;
        }
        if (Objects.isNull(collection)) {

            collection = newCollection;
        }
        boolean waited = Objects.nonNull(nextAttemptAt);
        nextAttemptAt = null;
        updatedAt = now;
        return promoted || waited;
    }

    public String getShortcode() {

        return shortcode;
    }

    public String getUrl() {

        return url;
    }

    public ReelSource getSource() {

        return source;
    }

    public @Nullable String getCollection() {

        return collection;
    }

    public ReelStatus getStatus() {

        return status;
    }

    public int getAttempts() {

        return attempts;
    }

    public @Nullable Instant getNextAttemptAt() {

        return nextAttemptAt;
    }

    public @Nullable Instant getClaimedAt() {

        return claimedAt;
    }

    public @Nullable String getLastError() {

        return lastError;
    }

    public @Nullable String getCaption() {

        return caption;
    }

    public @Nullable String getAuthor() {

        return author;
    }

    public @Nullable Integer getDurationSeconds() {

        return durationSeconds;
    }

    public @Nullable String getVideoPath() {

        return videoPath;
    }

    public @Nullable Instant getDownloadedAt() {

        return downloadedAt;
    }

    public @Nullable ReelAnalysis getAnalysis() {

        return analysis;
    }

    public @Nullable Long getChatId() {

        return chatId;
    }

    public Instant getCreatedAt() {

        return createdAt;
    }

    public Instant getUpdatedAt() {

        return updatedAt;
    }
}
