package com.formsai.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final int MAX_REPORTED_ISSUES = 10;
    private static final int PAYLOAD_TOO_LARGE = 413;

    public record ErrorBody(ErrorDetail error) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorDetail(ErrorCode code, String message, Map<String, Object> details) {
    }

    @ExceptionHandler(AppException.class)
    ResponseEntity<ErrorBody> handleExpected(AppException error, HttpServletRequest request) {
        if (error.code().status() >= 500) {
            log.error("{} {} failed with {}", request.getMethod(), request.getRequestURI(), error.code(), error);
        }
        int status = error instanceof PayloadTooLargeException ? PAYLOAD_TOO_LARGE : error.code().status();
        return body(status, error.code(), error.getMessage(), error.code().exposesDetails() ? error.details() : null);
    }

    @ExceptionHandler(BindException.class)
    ResponseEntity<ErrorBody> handleInvalidBody(BindException error) {
        List<Map<String, String>> issues = error.getFieldErrors().stream()
                .limit(MAX_REPORTED_ISSUES)
                .map(issue -> Map.of("path", issue.getField(), "message", String.valueOf(issue.getDefaultMessage())))
                .toList();
        return invalid("The request is not valid.", Map.of("issues", issues));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorBody> handleUnreadableBody(HttpMessageNotReadableException error) {
        boolean validJson = error.getCause() == null || error.getCause() instanceof MismatchedInputException;
        return invalid(validJson ? "The request is not valid." : "The request body must be valid JSON.", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ErrorBody> handleUnsupportedMediaType() {
        return invalid("The request is not valid.", null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ErrorBody> handleInvalidParameter(MethodArgumentTypeMismatchException error) {
        return invalid("The request parameters are not valid.",
                Map.of("issues", List.of(Map.of("path", error.getName(), "message", "Invalid value."))));
    }

    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
    ResponseEntity<ErrorBody> handleUnknownRoute() {
        return body(ErrorCode.NOT_FOUND.status(), ErrorCode.NOT_FOUND, "The requested resource was not found.", null);
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ResponseEntity<ErrorBody> handleDatabaseFailure(Exception error, HttpServletRequest request) {
        return failed(ErrorCode.DATABASE_UNAVAILABLE, "The database could not complete the request.", error, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorBody> handleUnexpected(Exception error, HttpServletRequest request) {
        return failed(ErrorCode.INTERNAL_ERROR, "Something went wrong. Please try again.", error, request);
    }

    private ResponseEntity<ErrorBody> failed(ErrorCode code, String message, Exception error, HttpServletRequest request) {
        log.error("{} {} failed", request.getMethod(), request.getRequestURI(), error);
        return body(code.status(), code, message, null);
    }

    private ResponseEntity<ErrorBody> invalid(String message, Map<String, Object> details) {
        return body(ErrorCode.VALIDATION_FAILED.status(), ErrorCode.VALIDATION_FAILED, message, details);
    }

    private ResponseEntity<ErrorBody> body(int status, ErrorCode code, String message, Map<String, Object> details) {
        return ResponseEntity.status(status).body(new ErrorBody(new ErrorDetail(code, message, details)));
    }
}
