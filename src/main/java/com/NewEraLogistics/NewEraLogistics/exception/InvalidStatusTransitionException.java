package com.NewEraLogistics.NewEraLogistics.exception;

import org.springframework.http.HttpStatus;

public class InvalidStatusTransitionException extends ApiException {

    public InvalidStatusTransitionException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
