package com.formsai.common.error;

import java.util.Map;

public class AiException extends AppException {

    private final boolean outputRejected;

    private AiException(String message, boolean outputRejected, Map<String, Object> details, Throwable cause) {
        super(ErrorCode.AI_UNAVAILABLE, message, details, cause);
        this.outputRejected = outputRejected;
    }

    public static AiException unavailable(String message, Map<String, Object> details, Throwable cause) {
        return new AiException(message, false, details, cause);
    }

    public static AiException rejected(String message, Map<String, Object> details) {
        return new AiException(message, true, details, null);
    }

    public boolean outputRejected() {
        return outputRejected;
    }
}
