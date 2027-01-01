package com.pgoogol.reels.shared.exception;

import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AppException.class)
    public ResponseEntity<ErrorResponse> handleApp(AppException ex) {

        log.warn("Serwis odrzucił żądanie: {}", ex.getErrorCode());
        ErrorResponse rejected = ErrorResponse.of(ex.getErrorCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus()).body(rejected);
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ErrorResponse handleUnauthenticated(AuthenticationException ex) {

        log.warn("Odrzucono żądanie bez sesji i poprawnego tokenu");
        return ErrorResponse.of(ErrorCodes.UNAUTHORIZED, ExceptionMessageConstants.UNAUTHORIZED);
    }

    /** Zwykle przeglądarka nie podała tokenu CSRF, bo ma otwartą starą stronę. */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ErrorResponse handleForbidden(AccessDeniedException ex) {

        log.warn("Odrzucono żądanie: {}", ex.getMessage());
        return ErrorResponse.of(ErrorCodes.FORBIDDEN, ExceptionMessageConstants.FORBIDDEN);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidBody(MethodArgumentNotValidException ex) {

        List<FieldError> errors = ex.getFieldErrors();
        String details = errors.stream()
            .map(this::describe)
            .sorted()
            .collect(Collectors.joining("; "));
        return validationFailed(details);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInvalidParameters(HandlerMethodValidationException ex) {

        List<ParameterValidationResult> results = ex.getParameterValidationResults();
        String details = results.stream()
            .map(this::describe)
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

    /** Odtwarzacz zrywa połączenie przy przewijaniu i wyjściu z rolki, więc nikt już nie słucha. */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleDisconnected(AsyncRequestNotUsableException ex) {

        log.debug("Odbiorca zerwał połączenie: {}", ex.getMessage());
    }

    /**
     * Wyjątki samego Springa niosą własny status, np. 404 dla nieznanego adresu
     * albo 405 dla złej metody. Bez tego każdy z nich wyglądałby jak błąd serwisu.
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

    private String describe(FieldError error) {

        return error.getField() + ": " + error.getDefaultMessage();
    }

    private String describe(ParameterValidationResult result) {

        MethodParameter parameter = result.getMethodParameter();
        List<MessageSourceResolvable> errors = result.getResolvableErrors();
        String messages = errors.stream()
            .map(MessageSourceResolvable::getDefaultMessage)
            .collect(Collectors.joining(", "));
        return parameter.getParameterName() + ": " + messages;
    }

    private ErrorResponse validationFailed(String details) {

        log.warn("Żądanie nie przeszło walidacji: {}", details);
        return ErrorResponse.of(ErrorCodes.VALIDATION_FAILED, details);
    }
}
