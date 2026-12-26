package com.formsai.common.error;

import java.util.Map;

public class SheetsException extends AppException {

    private final int httpStatus;

    public SheetsException(String message) {
        this(message, 0, null);
    }

    public SheetsException(String message, int httpStatus, Throwable cause) {
        super(ErrorCode.GOOGLE_SHEETS_FAILED, message, null, cause);
        this.httpStatus = httpStatus;
    }

    public SheetsException(String message, Map<String, Object> details, Throwable cause) {
        super(ErrorCode.GOOGLE_SHEETS_FAILED, message, details, cause);
        this.httpStatus = 0;
    }

    public int httpStatus() {
        return httpStatus;
    }
}
