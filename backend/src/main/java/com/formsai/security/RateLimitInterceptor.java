package com.formsai.security;

import com.formsai.config.AppProperties;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final boolean enabled;
    private final Map<Client, Window> windows = new ConcurrentHashMap<>();

    private record Client(String address, RateLimited.Policy policy) {
    }

    private record Window(long endsAt, int requests) {
    }

    public RateLimitInterceptor(AppProperties properties) {
        this.enabled = properties.rateLimitsEnabled();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        RateLimited limit = handler instanceof HandlerMethod method ? method.getMethodAnnotation(RateLimited.class) : null;
        if (!enabled || limit == null) {
            return true;
        }
        long now = System.currentTimeMillis();
        Window window = countRequest(new Client(addressOf(request), limit.value()), now);
        if (window.requests() > limit.value().limit) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf((window.endsAt() - now + 999) / 1000));
            throw new AppException(ErrorCode.RATE_LIMITED, limit.value().message);
        }
        return true;
    }

    private Window countRequest(Client client, long now) {
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> window.endsAt() <= now);
        }
        return windows.compute(client, (key, current) -> current == null || current.endsAt() <= now
                ? new Window(now + key.policy().window.toMillis(), 1)
                : new Window(current.endsAt(), current.requests() + 1));
    }

    private String addressOf(HttpServletRequest request) {
        return request.getRemoteAddr().replaceFirst("^(\\d+(?:\\.\\d+){3}):\\d+$", "$1");
    }
}
