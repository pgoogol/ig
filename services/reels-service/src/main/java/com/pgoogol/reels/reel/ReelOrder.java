package com.pgoogol.reels.reel;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;

/** Kolejność listy. */
public enum ReelOrder {

    NEWEST(Sort.by(Sort.Direction.DESC, "createdAt", "id")),

    /**
     * Musi być taka sama jak w {@link ReelRepository#lockNextWaiting}. Nawias jest potrzebny, bo bez
     * niego Spring dokleja przed wyrażeniem alias rolki.
     */
    QUEUE(JpaSort.unsafe("(case when r.source = META_EXPORT then 1 else 0 end)")
        .and(Sort.by("createdAt", "id")));

    private final Sort sort;

    ReelOrder(Sort sort) {

        this.sort = sort;
    }

    Sort sort() {

        return sort;
    }
}
