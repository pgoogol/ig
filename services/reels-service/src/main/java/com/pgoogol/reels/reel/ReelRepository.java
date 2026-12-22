package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ContentType;
import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ReelRepository extends JpaRepository<Reel, UUID> {

    /**
     * Wstawia nową rolkę w stanie NEW.
     *
     * @return 1 dla nowej rolki, 0, gdy taki shortcode już jest w tabeli
     */
    @Modifying
    @Query(nativeQuery = true, value = """
        insert into reel (id, shortcode, url, source, collection, status, chat_id,
                          created_at, updated_at)
        values (:id, :shortcode, :url, :source, :collection, 'NEW', cast(:chatId as bigint),
                :now, :now)
        on conflict (shortcode) do nothing
        """)
    int insertIfAbsent(UUID id, String shortcode, String url, String source,
                       @Nullable String collection, @Nullable Long chatId, Instant now);

    Optional<Reel> findByShortcode(String shortcode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reel r where r.shortcode = :shortcode")
    Optional<Reel> lockByShortcode(String shortcode);

    /**
     * Następna rolka do wzięcia, zablokowana do końca transakcji. Wiersze
     * zablokowane przez innego workera są pomijane, a zaległe z importu czekają,
     * aż skończą się pozostałe.
     */
    @Query(nativeQuery = true, value = """
        select * from reel
        where status = :status and (next_attempt_at is null or next_attempt_at <= :now)
        order by (source = 'META_EXPORT'), created_at, id
        limit 1
        for update skip locked
        """)
    Optional<Reel> lockNextWaiting(String status, Instant now);

    /** Miejsce w kolejce do pobrania, liczone od 1, w tej samej kolejności co wyżej. */
    @Query(nativeQuery = true, value = """
        select count(*)
        from reel ahead, reel mine
        where mine.shortcode = :shortcode
          and ahead.status = 'NEW'
          and (ahead.source = 'META_EXPORT', ahead.created_at, ahead.id)
              <= (mine.source = 'META_EXPORT', mine.created_at, mine.id)
        """)
    long positionInQueue(String shortcode);

    /** Oddaje do kolejki rolki, nad którymi praca trwa podejrzanie długo. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update versioned Reel r
        set r.status = :waiting, r.claimedAt = null, r.updatedAt = :now
        where r.status = :working and r.claimedAt < :claimedBefore
        """)
    int releaseClaimedBefore(ReelStatus working, ReelStatus waiting, Instant claimedBefore,
                             Instant now);

    @Query("""
        select r from Reel r
        where (:type is null or r.contentType = :type)
          and (:collection is null or r.collection = :collection)
          and (:status is null or r.status = :status)
          and (:source is null or r.source = :source)
        """)
    Page<Reel> search(@Nullable ContentType type, @Nullable String collection,
                      @Nullable ReelStatus status, @Nullable ReelSource source,
                      Pageable pageable);
}
