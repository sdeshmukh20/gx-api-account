package com.gx.account.exception;

import com.gx.account.model.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.UUID;

@RestControllerAdvice
public class GlobalApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalApiExceptionHandler.class);

    private UUID requestId(HttpServletRequest request) {
        String id = request.getHeader("X-Request-ID");
        if (id != null && !id.isBlank()) {
            try {
                return UUID.fromString(id);
            } catch (IllegalArgumentException ignored) {
                // Invalid external request IDs are replaced by a generated contract UUID.
            }
        }
        return UUID.randomUUID();
    }

    private ResponseEntity<ErrorResponse> response(HttpServletRequest request, ErrorCode code, String field) {
        return response(request, code, field, null);
    }

    private ResponseEntity<ErrorResponse> response(HttpServletRequest request, ErrorCode code, String field, String reason) {
        UUID requestId = requestId(request);
        ErrorResponse body = new ErrorResponse(code.getCode(), reason != null ? reason : code.getMessage(), requestId);
        body.setField(field);
        return ResponseEntity.status(code.getStatus()).header("X-Request-ID", requestId.toString()).body(body);
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
        return response(request, ex.getErrorCode(), ex.getField(), ex.getReason());
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class, IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> handleValidation(Exception ex, HttpServletRequest request) {
        return response(request, ErrorCode.VALIDATION_FAILED, null);
    }

    @ExceptionHandler({AuthenticationException.class})
    public ResponseEntity<ErrorResponse> handleAuthentication(Exception ex, HttpServletRequest request) {
        return response(request, ErrorCode.UNAUTHORIZED, null);
    }

    @ExceptionHandler({AccessDeniedException.class})
    public ResponseEntity<ErrorResponse> handleDenied(Exception ex, HttpServletRequest request) {
        return response(request, ErrorCode.FORBIDDEN, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return response(request, ErrorCode.NOT_FOUND, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        return response(request, ErrorCode.METHOD_NOT_ALLOWED, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        LOG.error("level=ERROR service=gx-api-account request-id={} event=unhandled_exception exception={} message=operation_failed",
                requestId(request), ex.getClass().getSimpleName());
        return response(request, ErrorCode.INTERNAL_ERROR, null);
    }
}
