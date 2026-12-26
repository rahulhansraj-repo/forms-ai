package com.formsai.auth;

import com.formsai.common.Cookies;
import com.formsai.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class SessionCookie {

    private static final String NAME = "forms_ai_session";
    private static final String PATH = "/";

    private final Cookies cookies;
    private final Duration lifetime;

    public SessionCookie(Cookies cookies, AppProperties properties) {
        this.cookies = cookies;
        this.lifetime = properties.sessionLifetime();
    }

    public String read(HttpServletRequest request) {
        return cookies.read(request, NAME);
    }

    public void write(HttpServletResponse response, String token) {
        cookies.write(response, NAME, token, PATH, lifetime);
    }

    public void clear(HttpServletResponse response) {
        cookies.clear(response, NAME, PATH);
    }
}
