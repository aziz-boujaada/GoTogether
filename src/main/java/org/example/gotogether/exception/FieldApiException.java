package org.example.gotogether.exception;

import org.springframework.http.HttpStatus;

public class FieldApiException extends RuntimeException {
    private final String field;
    private final HttpStatus status;

    public FieldApiException(String field, String message, HttpStatus status) {
        super(message);
        this.field = field;
        this.status = status;
    }

    public String getField() {
        return field;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
