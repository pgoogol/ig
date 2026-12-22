package com.pgoogol.reels.api;

import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import com.pgoogol.reels.shared.exception.NotFoundException;
import com.pgoogol.reels.shared.exception.UnauthorizedException;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Jedyne miejsce, w którym wyjątek zamienia się w odpowiedź. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleNotFound(NotFoundException ex) {

        log.warn("Nie znaleziono zasobu: {}", ex.getErrorCode());
        return ErrorResponse.of(ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleUnauthorized(UnauthorizedException ex) {

        log.warn("Odrzucono żądanie bez poprawnego tokenu");
        return ErrorResponse.of(ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidBody(MethodArgumentNotValidException ex) {

        String details = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .sorted()
            .collect(Collectors.joining("; "));
        return validationFailed(details);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidParameters(HandlerMethodValidationException ex) {

        String details = ex.getParameterValidationResults().stream()
            .flatMap(result -> result.getResolvableErrors().stream()
                .map(error -> result.getMethodParameter().getParameterName() + ": "
                    + error.getDefaultMessage()))
            .sorted()
            .collect(Collectors.joining("; "));
        return validationFailed(details);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleParameterType(MethodArgumentTypeMismatchException ex) {

        String details = ExceptionMessageConstants.INVALID_PARAMETER
            .formatted(ex.getName(), ex.getValue());
        return validationFailed(details);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleUnreadableBody(HttpMessageNotReadableException ex) {

        return validationFailed(ExceptionMessageConstants.UNREADABLE_BODY);
    }

    /**
     * Wyjątki samego Springa niosą własny status (404 dla nieznanego adresu, 405
     * dla złej metody). Reszta to błąd serwisu.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleOther(Exception ex) {

        if (ex instanceof org.springframework.web.ErrorResponse framework) {

            HttpStatusCode status = framework.getStatusCode();
            log.warn("Odrzucono żądanie: {}", ex.getMessage());
            ErrorResponse rejected = ErrorResponse.of(ErrorCodes.REQUEST_REJECTED,
                ExceptionMessageConstants.REQUEST_REJECTED);
            return ResponseEntity.status(status).body(rejected);
        }
        log.error("Nieoczekiwany błąd", ex);
        ErrorResponse failure = ErrorResponse.of(ErrorCodes.INTERNAL_ERROR,
            ExceptionMessageConstants.INTERNAL_ERROR);
        return ResponseEntity.internalServerError().body(failure);
    }

    private ErrorResponse validationFailed(String details) {

        log.warn("Żądanie nie przeszło walidacji: {}", details);
        return ErrorResponse.of(ErrorCodes.VALIDATION_FAILED, details);
    }
}
