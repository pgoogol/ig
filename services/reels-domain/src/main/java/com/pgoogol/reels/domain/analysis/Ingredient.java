package com.pgoogol.reels.domain.analysis;

import java.util.Objects;
import java.util.Optional;

/**
 * @param amount tekst, bo rolki podają też {@code 1/2} i {@code 2-3}
 */
public record Ingredient(String name, Optional<String> amount, Optional<String> unit,
                         Optional<String> note) {

    public Ingredient {

        Objects.requireNonNull(name, "name");
    }
}
