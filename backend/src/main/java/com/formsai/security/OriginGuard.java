package com.formsai.security;

import com.formsai.config.AppProperties;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class OriginGuard implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private final Set<String> allowedOrigins;

    public OriginGuard(AppProperties properties) {
        String frontendOrigin = properties.frontendOrigin();
        String apiOrigin = properties.google().redirectOrigin();
        this.allowedOrigins = frontendOrigin.equals(apiOrigin) ? Set.of(apiOrigin) : Set.of(frontendOrigin, apiOrigin);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null && !SAFE_METHODS.contains(request.getMethod()) && !allowedOrigins.contains(origin)) {
            throw new AppException(ErrorCode.FORBIDDEN, "Requests from this origin are not allowed.");
        }
        return true;
    }
}
