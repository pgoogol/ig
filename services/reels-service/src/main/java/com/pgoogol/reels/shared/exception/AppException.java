package com.pgoogol.reels.shared.exception;

import java.util.Objects;

/** Bazowy wyjątek serwisu, zawsze z kodem, na którym może się oprzeć klient. */
public abstract class AppException extends RuntimeException {

    private final String errorCode;

    protected AppException(String errorCode, String message) {

        super(message);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }

    public String getErrorCode() {

        return errorCode;
    }
}
