package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ContentType;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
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

    @Column(name = "downloaded_at")
    private Instant downloadedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type")
    private ContentType contentType;

    @Column(name = "chat_id")
    private Long chatId;

    @Column(name = "notified_at")
    private Instant notifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Reel() {

    }

    /** Worker zaczyna krok. */
    void claim(WorkerStep step, Instant now) {

        if (!Objects.equals(status, step.waiting())) {

            throw new IllegalStateException("Rolka %s ma stan %s, a krok %s bierze %s"
                .formatted(shortcode, status, step, step.waiting()));
        }
        status = step.working();
        claimedAt = now;
        nextAttemptAt = null;
        updatedAt = now;
    }

    /** Nieudana rolka zaczyna od początku, na prośbę tego, kto wysłał ją ponownie. */
    public void requeue(ReelSource newSource, @Nullable String newCollection,
                        @Nullable Long newChatId, Instant now) {

        status = ReelStatus.NEW;
        source = newSource;
        chatId = newChatId;
        if (Objects.nonNull(newCollection)) {

            collection = newCollection;
        }
        attempts = 0;
        nextAttemptAt = null;
        claimedAt = null;
        lastError = null;
        notifiedAt = null;
        updatedAt = now;
    }

    /**
     * Ktoś wysłał rolkę, która już czeka albo się przetwarza. Zaległa rolka z
     * importu przejmuje jego pierwszeństwo, a czat dostaje wynik, jeśli rolka
     * nie miała dotąd odbiorcy.
     *
     * @return czy rolka awansowała z zaległych
     */
    public boolean join(ReelSource newSource, @Nullable String newCollection,
                        @Nullable Long newChatId, Instant now) {

        boolean promoted = source.isBacklog() && !newSource.isBacklog();
        if (promoted) {

            source = newSource;
        }
        if (Objects.isNull(chatId)) {

            chatId = newChatId;
        }
        if (Objects.isNull(collection)) {

            collection = newCollection;
        }
        updatedAt = now;
        return promoted;
    }

    public UUID getId() {

        return id;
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

    public @Nullable Instant getDownloadedAt() {

        return downloadedAt;
    }

    public @Nullable ContentType getContentType() {

        return contentType;
    }

    public @Nullable Long getChatId() {

        return chatId;
    }

    public @Nullable Instant getNotifiedAt() {

        return notifiedAt;
    }

    public Instant getCreatedAt() {

        return createdAt;
    }

    public Instant getUpdatedAt() {

        return updatedAt;
    }
}
