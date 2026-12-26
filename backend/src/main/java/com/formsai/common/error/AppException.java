package com.formsai.common.error;

import java.util.Map;

public class AppException extends RuntimeException {

    private final ErrorCode code;
    private final transient Map<String, Object> details;

    public AppException(ErrorCode code, String message) {
        this(code, message, null, null);
    }

    public AppException(ErrorCode code, String message, Map<String, Object> details, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.details = details;
    }

    public static AppException notFound(String resource) {
        return new AppException(ErrorCode.NOT_FOUND, resource + " was not found.");
    }

    public static AppException unauthenticated() {
        return new AppException(ErrorCode.AUTHENTICATION_REQUIRED, "Your session has expired. Please log in again.");
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
