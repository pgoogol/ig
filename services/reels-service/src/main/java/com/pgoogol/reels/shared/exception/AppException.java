package com.pgoogol.reels.shared.exception;

import java.util.Objects;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Jedyny własny wyjątek serwisu: przypadki różnią się kodem błędu, a nie klasą. */
@Getter
public class AppException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public AppException(HttpStatus status, String errorCode, String message) {

        super(message);
        this.status = Objects.requireNonNull(status, "status");
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }
}
