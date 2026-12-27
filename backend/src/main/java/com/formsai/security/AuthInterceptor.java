package com.formsai.security;

import com.formsai.config.AppProperties;
import com.formsai.exception.AppException;
import com.formsai.service.auth.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private static final String BROWSER_NAVIGATION_PREFIX = "/auth/google";

    private final SessionService sessions;
    private final SessionCookie sessionCookie;
    private final String loginUrl;

    public AuthInterceptor(SessionService sessions, SessionCookie sessionCookie, AppProperties properties) {
        this.sessions = sessions;
        this.sessionCookie = sessionCookie;
        this.loginUrl = properties.frontendOrigin() + "/login";
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String token = sessionCookie.read(request);
        Optional<CurrentUser> user = token == null ? Optional.empty() : sessions.resolve(token);
        if (user.isPresent()) {
            request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, user.get());
            return true;
        }
        if (token != null) {
            sessionCookie.clear(response);
        }
        if (request.getRequestURI().startsWith(BROWSER_NAVIGATION_PREFIX)) {
            response.sendRedirect(loginUrl);
            return false;
        }
        throw AppException.unauthenticated();
    }
}
