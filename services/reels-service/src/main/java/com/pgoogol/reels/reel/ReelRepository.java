package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.model.ReelSource;
import com.pgoogol.reels.domain.model.ReelStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    /** @return 1 dla nowej rolki, 0, gdy taki shortcode już jest w tabeli */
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
     * Wiersze zablokowane przez innego workera są pomijane, a zaległe z importu
     * czekają, aż skończą się pozostałe.
     *
     * @param withBacklog czy wolno wziąć rolkę z importu
     */
    @Query(nativeQuery = true, value = """
        select * from reel
        where status = :status and (next_attempt_at is null or next_attempt_at <= :now)
          and (:withBacklog or source <> 'META_EXPORT')
        order by (source = 'META_EXPORT'), created_at, id
        limit 1
        for update skip locked
        """)
    Optional<Reel> lockNextWaiting(String status, boolean withBacklog, Instant now);

    long countBySourceAndDownloadStartedAtAfter(ReelSource source, Instant since);

    long countByDownloadedAtAfter(Instant since);

    long countByStatusIn(List<ReelStatus> statuses);

    /** Najstarszy wynik, na który czeka czat. */
    @Query("""
        select r from Reel r
        where r.chatId is not null and r.status in (ANALYZED, FAILED)
        order by r.updatedAt
        limit 1
        """)
    Optional<Reel> findNextToNotify();

    /** Rolka wysłana w międzyczasie od nowa zatrzymuje odbiorcę, bo na jej wynik ktoś czeka. */
    @Modifying
    @Query(nativeQuery = true, value = """
        update reel
        set chat_id = null, delay_notified = false, version = version + 1
        where shortcode = :shortcode and status in ('ANALYZED', 'FAILED')
        """)
    void markNotified(String shortcode);

    /**
     * Rolka, na którą czat poczeka dłużej niż do podanej chwili i jeszcze o tym nie wie. Kolumny
     * {@code delay_notified} potrzebuje tylko powiadamianie, więc encja jej nie ma.
     */
    @Query(nativeQuery = true, value = """
        select * from reel
        where chat_id is not null and next_attempt_at > :later and not delay_notified
        order by updated_at
        limit 1
        """)
    Optional<Reel> findNextDelayed(Instant later);

    @Modifying
    @Query(nativeQuery = true, value = """
        update reel set delay_notified = true
        where shortcode = :shortcode and next_attempt_at is not null
        """)
    void markDelayNotified(String shortcode);

    /** Rolki, po które ostatnio poszliśmy do Instagrama, od najnowszej. */
    @Query("""
        select r from Reel r
        where r.downloadStartedAt is not null
        order by r.downloadStartedAt desc
        limit :count
        """)
    List<Reel> findLatestDownloads(int count);

    /** Warunki i kolejność muszą być takie same jak w {@link #lockNextWaiting}. */
    @Query(nativeQuery = true, value = """
        select count(*)
        from reel ahead, reel mine
        where mine.shortcode = :shortcode
          and ahead.status = 'NEW'
          and (ahead.next_attempt_at is null or ahead.next_attempt_at <= :now)
          and (ahead.source = 'META_EXPORT', ahead.created_at, ahead.id)
              <= (mine.source = 'META_EXPORT', mine.created_at, mine.id)
        """)
    long positionInQueue(String shortcode, Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update versioned Reel r
        set r.status = :waiting, r.claimedAt = null, r.updatedAt = :now
        where r.status = :working and r.claimedAt < :claimedBefore
        """)
    int releaseClaimedBefore(ReelStatus working, ReelStatus waiting, Instant claimedBefore,
                             Instant now);

    @Query("""
        select distinct r.analysis.contentType from Reel r
        where r.analysis.contentType is not null
        order by r.analysis.contentType
        """)
    List<String> findContentTypes();

    @Query("""
        select distinct r.collection from Reel r
        where r.collection is not null
        order by r.collection
        """)
    List<String> findCollections();

    /** Kolumnę {@code search_text} i funkcję {@code contains_words} opisuje migracja V5. */
    @Query("""
        select r from Reel r
        where function(contains_words as Boolean, column(r.search_text as String), :words)
          and (:type is null or r.analysis.contentType = :type)
          and (:collection is null or r.collection = :collection)
          and r.status in :statuses
          and (:source is null or r.source = :source)
        """)
    Page<Reel> search(String words, @Nullable String type, @Nullable String collection,
                      Collection<ReelStatus> statuses, @Nullable ReelSource source,
                      Pageable pageable);
}
