package com.moadok.server.common.exception;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public record ErrorResponse(
        int status,
        String code,
        String message,
        List<FieldError> errors,
        LocalDateTime timestamp
) {

    public record FieldError(String field, String reason) {
    }

    public static ErrorResponse of(ErrorCode errorCode, String message, List<FieldError> errors) {
        return new ErrorResponse(
                errorCode.getStatus().value(),
                errorCode.name(),
                message,
                errors == null ? List.of() : errors,
                LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0)
        );
    }

    public static ErrorResponse of(ErrorCode errorCode) {
        return of(errorCode, errorCode.getMessage(), List.of());
    }
}