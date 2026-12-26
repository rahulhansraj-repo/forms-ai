package com.formsai.common.error;

public class PayloadTooLargeException extends ValidationException {

    public PayloadTooLargeException() {
        super("The request body is too large.");
    }
}
