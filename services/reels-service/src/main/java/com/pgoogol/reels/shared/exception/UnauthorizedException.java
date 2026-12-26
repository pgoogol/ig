package com.pgoogol.reels.shared.exception;

public class UnauthorizedException extends AppException {

    public UnauthorizedException(String errorCode, String message) {

        super(errorCode, message);
    }
}
