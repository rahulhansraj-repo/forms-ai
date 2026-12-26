package com.formsai.common.error;

import java.util.Map;

public class ValidationException extends AppException {

    public ValidationException(String message) {
        this(message, null, null);
    }

    public ValidationException(String message, Map<String, Object> details) {
        this(message, details, null);
    }

    public ValidationException(String message, Map<String, Object> details, Throwable cause) {
        super(ErrorCode.VALIDATION_FAILED, message, details, cause);
    }

    public static ValidationException forField(String field, String message) {
        return new ValidationException(message, Map.of("field", field));
    }
}
