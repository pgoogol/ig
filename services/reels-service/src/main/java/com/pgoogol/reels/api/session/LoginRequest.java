package com.pgoogol.reels.api.session;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param password BCrypt nie bierze pod uwagę znaków po siedemdziesiątym drugim
 */
public record LoginRequest(@NotBlank @Size(max = 72) String password) {

    /** Hasło nie może trafić do logów razem z żądaniem. */
    @Override
    public String toString() {

        return "LoginRequest[]";
    }
}
