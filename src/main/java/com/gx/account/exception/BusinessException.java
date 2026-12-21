package com.gx.account.exception;

public class BusinessException extends RuntimeException {
    private final ErrorCode errorCode;
    private final String field;
    private final String reason;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null, null);
    }

    public BusinessException(ErrorCode errorCode, String field) {
        this(errorCode, field, null);
    }

    public BusinessException(ErrorCode errorCode, String field, String reason) {
        super(reason != null ? reason : errorCode.getMessage());
        this.errorCode = errorCode;
        this.field = field;
        this.reason = reason;
    }

    public ErrorCode getErrorCode() { return errorCode; }
    public String getField() { return field; }
    public String getReason() { return reason; }
}
