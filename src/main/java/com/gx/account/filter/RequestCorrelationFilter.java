package com.gx.account.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@Component
public class RequestCorrelationFilter extends OncePerRequestFilter {
    private static final Logger LOG = org.slf4j.LoggerFactory.getLogger(RequestCorrelationFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = request.getHeader("X-Request-ID");
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }

        long startedAt = System.nanoTime();
        MDC.put("request-id", requestId);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String userId = authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName())
                ? authentication.getName()
                : "anonymous";
        MDC.put("user-id", userId);
        MDC.put("trace-id", "");
        MDC.put("span-id", "");
        response.setHeader("X-Request-ID", requestId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            Authentication authenticationAtCompletion = SecurityContextHolder.getContext().getAuthentication();
            String completedUserId = authenticationAtCompletion != null && authenticationAtCompletion.isAuthenticated()
                    && !"anonymousUser".equals(authenticationAtCompletion.getName())
                    ? authenticationAtCompletion.getName()
                    : "anonymous";
            long durationMs = (System.nanoTime() - startedAt) / 1_000_000;
            LOG.info("level=INFO service=gx-api-account request-id={} user-id={} trace-id= span-id= method={} path={} status={} duration-ms={} event=http_request_completed",
                    requestId, completedUserId, request.getMethod(), request.getRequestURI(), response.getStatus(), durationMs);
            MDC.clear();
        }
    }
}
