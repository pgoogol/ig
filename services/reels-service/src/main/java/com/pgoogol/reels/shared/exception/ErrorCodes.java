package com.pgoogol.reels.shared.exception;

import lombok.experimental.UtilityClass;

/** Kody błędów, które potrafi zwrócić ten serwis. Kod jest kontraktem dla klienta. */
@UtilityClass
public class ErrorCodes {

    public static final String REEL_NOT_FOUND = "REEL_NOT_FOUND";

    /** Brak nagłówka z tokenem albo zły token. */
    public static final String UNAUTHORIZED = "UNAUTHORIZED";

    /** Treść żądania albo parametr nie spełnia ograniczeń z kontraktu. */
    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";

    /** Żądanie, którego serwis nie obsługuje: nieznany adres, metoda, typ treści. */
    public static final String REQUEST_REJECTED = "REQUEST_REJECTED";

    /** Błąd, którego nie potrafimy nazwać. Szczegóły zostają w logach. */
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";
}
