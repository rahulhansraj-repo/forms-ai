package com.formsai.common.error;

public class GoogleAuthException extends AppException {

    public GoogleAuthException(ErrorCode code, String message) {
        super(code, message);
    }

    public GoogleAuthException(ErrorCode code, String message, Throwable cause) {
        super(code, message, null, cause);
    }
}
