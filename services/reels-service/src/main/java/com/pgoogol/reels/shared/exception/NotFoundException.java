package com.pgoogol.reels.shared.exception;

public class NotFoundException extends AppException {

    public NotFoundException(String errorCode, String message) {

        super(errorCode, message);
    }
}
