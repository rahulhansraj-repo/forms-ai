package com.formsai.common.error;

public enum ErrorCode {
    VALIDATION_FAILED(400, true),
    AUTHENTICATION_REQUIRED(401, false),
    INVALID_CREDENTIALS(401, false),
    FORBIDDEN(403, false),
    NOT_FOUND(404, false),
    CONFLICT(409, false),
    EMAIL_ALREADY_REGISTERED(409, false),
    VERSION_CONFLICT(409, true),
    GOOGLE_NOT_CONNECTED(409, false),
    GOOGLE_RECONNECT_REQUIRED(409, false),
    GOOGLE_SHEETS_ACCESS_REQUIRED(409, false),
    CONFIRMATION_REQUIRED(409, true),
    PUBLISH_IN_PROGRESS(409, false),
    RATE_LIMITED(429, false),
    GOOGLE_OAUTH_FAILED(502, false),
    GOOGLE_FORMS_FAILED(502, false),
    GOOGLE_SHEETS_FAILED(502, true),
    PUBLISH_FAILED(502, true),
    EXTERNAL_SERVICE_FAILED(502, false),
    AI_UNAVAILABLE(503, false),
    DATABASE_UNAVAILABLE(503, false),
    INTERNAL_ERROR(500, false);

    private final int status;
    private final boolean exposesDetails;

    ErrorCode(int status, boolean exposesDetails) {
        this.status = status;
        this.exposesDetails = exposesDetails;
    }

    public int status() {
        return status;
    }

    public boolean exposesDetails() {
        return exposesDetails;
    }
}
