package com.pgoogol.reels.api;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Stronicowanie w kontrakcie, niezależne od tego, jak Spring serializuje {@code Page}. */
public record PageResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {

        List<E> elements = page.getContent();
        List<T> content = elements.stream().map(mapper).toList();
        return new PageResponse<>(content, page.getNumber(), page.getSize(),
            page.getTotalElements(), page.getTotalPages());
    }
}
