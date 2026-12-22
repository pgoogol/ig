package com.pgoogol.reels.api;

import com.pgoogol.reels.common.TraceIdFilter;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;

/** Jednolity format błędu API. */
public record ErrorResponse(String errorCode, String message, Instant timestamp,
                            @Nullable String traceId) {

    public static ErrorResponse of(String errorCode, String message) {

        Instant now = Instant.now();
        String traceId = MDC.get(TraceIdFilter.TRACE_ID);
        return new ErrorResponse(errorCode, message, now, traceId);
    }
}
