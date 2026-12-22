package com.pgoogol.reels.shared.exception;

/** Brak albo zły token, HTTP 401. */
public class UnauthorizedException extends AppException {

    public UnauthorizedException(String errorCode, String message) {

        super(errorCode, message);
    }
}
