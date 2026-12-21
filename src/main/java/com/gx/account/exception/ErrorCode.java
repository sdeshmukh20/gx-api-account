package com.gx.account.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    VALIDATION_FAILED("ER_400", "Invalid request", HttpStatus.BAD_REQUEST),
    UNPROCESSABLE("ER_422", "Unprocessable request", HttpStatus.UNPROCESSABLE_ENTITY),
    UNAUTHORIZED("ER_401", "Authentication required", HttpStatus.UNAUTHORIZED),
    FORBIDDEN("ER_403", "Access denied", HttpStatus.FORBIDDEN),
    NOT_FOUND("ER_404", "Resource not found", HttpStatus.NOT_FOUND),
    REGISTERED_CUSTOMER_NOT_FOUND("ER_404_CUSTOMER", "Registered customer not found", HttpStatus.NOT_FOUND),
    CONFLICT("ER_409", "Resource conflict", HttpStatus.CONFLICT),
    INTERNAL_ERROR("ER_500", "An unexpected error occurred", HttpStatus.INTERNAL_SERVER_ERROR),
    METHOD_NOT_ALLOWED("ER_405", "Method not allowed", HttpStatus.METHOD_NOT_ALLOWED);

    private final String code;
    private final String message;
    private final HttpStatus status;

    ErrorCode(String code, String message, HttpStatus status) {
        this.code = code;
        this.message = message;
        this.status = status;
    }

    public String getCode() { return code; }
    public String getMessage() { return message; }
    public HttpStatus getStatus() { return status; }
}
