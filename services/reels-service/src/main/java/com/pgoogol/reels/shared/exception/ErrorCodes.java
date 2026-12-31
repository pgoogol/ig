package com.pgoogol.reels.shared.exception;

import lombok.experimental.UtilityClass;

/** Kod jest kontraktem dla klienta: zmiana wartości psuje front i rozszerzenie. */
@UtilityClass
public class ErrorCodes {

    public static final String REEL_NOT_FOUND = "REEL_NOT_FOUND";

    public static final String REEL_NOT_ANALYZED = "REEL_NOT_ANALYZED";

    public static final String VIDEO_NOT_FOUND = "VIDEO_NOT_FOUND";

    public static final String UNAUTHORIZED = "UNAUTHORIZED";

    public static final String WRONG_PASSWORD = "WRONG_PASSWORD";

    public static final String LOGIN_BLOCKED = "LOGIN_BLOCKED";

    public static final String FORBIDDEN = "FORBIDDEN";

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";

    public static final String REQUEST_REJECTED = "REQUEST_REJECTED";

    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";
}
