package com.formsai.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.util.Json;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.stereotype.Component;

@Component
public class GoogleOAuthStateCookie {

    private static final String NAME = "forms_ai_google_oauth";
    private static final String PATH = "/auth/google";
    private static final Duration LIFETIME = Duration.ofMinutes(10);

    public record PendingAuthorization(String state, String returnTo) {

        private static final PendingAuthorization NONE = new PendingAuthorization(null, null);
    }

    private final Cookies cookies;

    public GoogleOAuthStateCookie(Cookies cookies) {
        this.cookies = cookies;
    }

    public PendingAuthorization read(HttpServletRequest request) {
        String cookie = cookies.read(request, NAME);
        if (cookie == null) {
            return PendingAuthorization.NONE;
        }
        try {
            JsonNode value = Json.read(new String(Base64.getUrlDecoder().decode(cookie), StandardCharsets.UTF_8));
            return new PendingAuthorization(value.path("state").textValue(), value.path("returnTo").textValue());
        } catch (IllegalArgumentException malformed) {
            return PendingAuthorization.NONE;
        }
    }

    public void write(HttpServletResponse response, PendingAuthorization pending) {
        byte[] json = Json.write(pending).getBytes(StandardCharsets.UTF_8);
        cookies.write(response, NAME, Base64.getUrlEncoder().withoutPadding().encodeToString(json), PATH, LIFETIME);
    }

    public void clear(HttpServletResponse response) {
        cookies.clear(response, NAME, PATH);
    }
}
