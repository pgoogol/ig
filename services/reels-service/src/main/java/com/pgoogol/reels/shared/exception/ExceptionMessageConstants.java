package com.pgoogol.reels.shared.exception;

import lombok.experimental.UtilityClass;

@UtilityClass
public class ExceptionMessageConstants {

    public static final String REEL_NOT_FOUND = "Nie ma rolki %s";

    public static final String REEL_NOT_ANALYZED = "Rolka %s nie ma notatki, jej stan to %s";

    public static final String VIDEO_NOT_FOUND = "Nie ma filmu z rolki %s";

    public static final String UNAUTHORIZED =
        "Zaloguj się albo podaj nagłówek Authorization: Bearer <token>";

    public static final String WRONG_PASSWORD = "Złe hasło";

    public static final String LOGIN_BLOCKED = "Za dużo błędnych haseł. Spróbuj za %d minut";

    public static final String FORBIDDEN =
        "Odśwież stronę i spróbuj jeszcze raz, a w konsoli podaj nagłówek Authorization";

    public static final String UNREADABLE_BODY = "Treść żądania nie jest poprawnym JSON-em";

    public static final String INVALID_PARAMETER = "Niepoprawna wartość parametru %s: %s";

    public static final String REQUEST_REJECTED = "Serwis nie obsługuje takiego żądania";

    public static final String INTERNAL_ERROR = "Wystąpił nieoczekiwany błąd";
}
