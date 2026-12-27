package com.formsai.exception;

public class PayloadTooLargeException extends ValidationException {

    public PayloadTooLargeException() {
        super("The request body is too large.");
    }
}
