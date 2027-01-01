package com.pgoogol.reels.reel;

import org.springframework.data.domain.Sort;

/** Kolejność listy. */
public enum ReelOrder {

    NEWEST(Sort.by(Sort.Direction.DESC, "createdAt", "id")),

    /** Musi być taka sama jak w {@link ReelRepository#lockNextWaiting}. */
    QUEUE(Sort.by("backlog", "createdAt", "id"));

    private final Sort sort;

    ReelOrder(Sort sort) {

        this.sort = sort;
    }

    Sort sort() {

        return sort;
    }
}
