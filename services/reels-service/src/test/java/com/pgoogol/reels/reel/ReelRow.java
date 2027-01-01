package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Wiersz tabeli {@code reel} do testów, w dowolnym stanie. Domyślnie nowa rolka z
 * bota, dodana przed chwilą.
 */
public final class ReelRow {

    private final String shortcode;
    private ReelSource source = ReelSource.TELEGRAM;
    private ReelStatus status = ReelStatus.NEW;
    private Duration age = Duration.ofSeconds(1);
    private int attempts;
    private Instant nextAttemptAt;
    private Instant claimedAt;
    private Long chatId;
    private String collection;
    private String caption;
    private String contentType;
    private Instant downloadStartedAt;

    private ReelRow(String shortcode) {

        this.shortcode = shortcode;
    }

    public static ReelRow reel(String shortcode) {

        return new ReelRow(shortcode);
    }

    public ReelRow source(ReelSource value) {

        source = value;
        return this;
    }

    public ReelRow status(ReelStatus value) {

        status = value;
        return this;
    }

    public ReelRow age(Duration value) {

        age = value;
        return this;
    }

    public ReelRow attempts(int value) {

        attempts = value;
        return this;
    }

    public ReelRow nextAttemptAt(Instant value) {

        nextAttemptAt = value;
        return this;
    }

    public ReelRow claimedAt(Instant value) {

        claimedAt = value;
        return this;
    }

    public ReelRow chatId(Long value) {

        chatId = value;
        return this;
    }

    public ReelRow collection(String value) {

        collection = value;
        return this;
    }

    public ReelRow caption(String value) {

        caption = value;
        return this;
    }

    public ReelRow contentType(String value) {

        contentType = value;
        return this;
    }

    public ReelRow downloadStartedAt(Instant value) {

        downloadStartedAt = value;
        return this;
    }

    public void insert(JdbcClient jdbcClient) {

        Instant now = Instant.now();
        Instant createdAt = now.minus(age);
        Timestamp created = Timestamp.from(createdAt);
        jdbcClient.sql("""
                insert into reel (id, shortcode, url, source, status, attempts, next_attempt_at,
                                  claimed_at, chat_id, collection, caption, video_path,
                                  content_type, last_error, download_started_at, created_at,
                                  updated_at)
                values (:id, :shortcode, :url, :source, :status, :attempts, :nextAttemptAt,
                        :claimedAt, :chatId, :collection, :caption, :videoPath,
                        :contentType, :lastError, :downloadStartedAt, :created,
                        :created)
                """)
            .param("id", UUID.randomUUID())
            .param("shortcode", shortcode)
            .param("url", "https://www.instagram.com/reel/" + shortcode + "/")
            .param("source", source.name())
            .param("status", status.name())
            .param("attempts", attempts)
            .param("nextAttemptAt", timestamp(nextAttemptAt), Types.TIMESTAMP)
            .param("claimedAt", timestamp(claimedAt), Types.TIMESTAMP)
            .param("chatId", chatId, Types.BIGINT)
            .param("collection", collection, Types.VARCHAR)
            .param("caption", caption, Types.VARCHAR)
            .param("videoPath", shortcode + ".mp4")
            .param("contentType", contentType, Types.VARCHAR)
            .param("downloadStartedAt", timestamp(downloadStartedAt), Types.TIMESTAMP)
            .param("lastError", lastError(), Types.VARCHAR)
            .param("created", created)
            .update();
    }

    private String lastError() {

        boolean hasFailed = Objects.equals(status, ReelStatus.FAILED) || attempts > 0;
        if (hasFailed) {

            return "poprzedni błąd";
        }
        return null;
    }

    private static Timestamp timestamp(Instant instant) {

        if (Objects.isNull(instant)) {

            return null;
        }
        return Timestamp.from(instant);
    }
}
