package com.formsai.google;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.auth.CurrentUser;
import com.formsai.common.Cookies;
import com.formsai.common.Json;
import com.formsai.common.SecretTokens;
import com.formsai.config.AppProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GoogleAccountController {

    private static final Logger log = LoggerFactory.getLogger(GoogleAccountController.class);

    private static final String STATE_COOKIE = "forms_ai_google_oauth";
    private static final String STATE_COOKIE_PATH = "/auth/google";
    private static final Duration STATE_LIFETIME = Duration.ofMinutes(10);
    private static final String DEFAULT_RETURN_PATH = "/settings";
    private static final int MAX_RETURN_PATH_LENGTH = 200;
    private static final Pattern SAFE_RETURN_PATH = Pattern.compile("/(?!/)[A-Za-z0-9\\-._~/]*");

    private record PendingAuthorization(String state, String returnTo) {
    }

    public record ConnectionResponse(ConnectionView connection) {
    }

    public record ConnectionView(boolean connected, String email, Instant connectedAt, Capabilities capabilities) {

        private static final ConnectionView DISCONNECTED =
                new ConnectionView(false, null, null, new Capabilities(false, false));

        static ConnectionView of(GoogleAccount account) {
            return new ConnectionView(true, account.email(), account.createdAt(),
                    new Capabilities(account.canManageForms(), account.canManageSheets()));
        }
    }

    public record Capabilities(boolean forms, boolean sheets) {
    }

    private final GoogleAccountService accounts;
    private final GoogleOAuthClient oauth;
    private final Cookies cookies;
    private final String frontendOrigin;

    GoogleAccountController(GoogleAccountService accounts, GoogleOAuthClient oauth, Cookies cookies, AppProperties properties) {
        this.accounts = accounts;
        this.oauth = oauth;
        this.cookies = cookies;
        this.frontendOrigin = properties.frontendOrigin();
    }

    @GetMapping("/auth/google")
    public ResponseEntity<Void> startAuthorization(@RequestParam(required = false) String returnTo, HttpServletResponse response) {
        String state = SecretTokens.generate();
        String url = oauth.authorizationUrl(state);
        String pending = Json.write(new PendingAuthorization(state, safeReturnPath(returnTo)));
        cookies.write(response, STATE_COOKIE,
                Base64.getUrlEncoder().withoutPadding().encodeToString(pending.getBytes(StandardCharsets.UTF_8)),
                STATE_COOKIE_PATH, STATE_LIFETIME);
        return redirect(url);
    }

    @GetMapping("/auth/google/callback")
    public ResponseEntity<Void> finishAuthorization(CurrentUser user, @RequestParam(required = false) String code,
                                                    @RequestParam(required = false) String state,
                                                    @RequestParam(required = false) String error,
                                                    HttpServletRequest request, HttpServletResponse response) {
        PendingAuthorization pending = readPending(request);
        cookies.clear(response, STATE_COOKIE, STATE_COOKIE_PATH);
        boolean granted = isBlank(error) && !isBlank(code) && !isBlank(state);
        String status = granted ? connect(user, code, state, pending.state()) : "denied";
        return redirect(frontendOrigin + safeReturnPath(pending.returnTo()) + "?google=" + status);
    }

    @GetMapping("/integrations/google/status")
    public ConnectionResponse status(CurrentUser user) {
        return new ConnectionResponse(accounts.find(user.id()).map(ConnectionView::of).orElse(ConnectionView.DISCONNECTED));
    }

    @DeleteMapping("/integrations/google")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(CurrentUser user) {
        accounts.disconnect(user.id());
    }

    private String connect(CurrentUser user, String code, String state, String expectedState) {
        try {
            accounts.connect(user.id(), code, state, expectedState);
            return "connected";
        } catch (RuntimeException error) {
            log.warn("Google account connection failed for user {}", user.id(), error);
            return "error";
        }
    }

    private PendingAuthorization readPending(HttpServletRequest request) {
        String cookie = cookies.read(request, STATE_COOKIE);
        if (cookie == null) {
            return new PendingAuthorization(null, null);
        }
        try {
            JsonNode value = Json.read(new String(Base64.getUrlDecoder().decode(cookie), StandardCharsets.UTF_8));
            return new PendingAuthorization(value.path("state").textValue(), value.path("returnTo").textValue());
        } catch (IllegalArgumentException malformed) {
            return new PendingAuthorization(null, null);
        }
    }

    private String safeReturnPath(String candidate) {
        boolean safe = candidate != null && candidate.length() <= MAX_RETURN_PATH_LENGTH
                && SAFE_RETURN_PATH.matcher(candidate).matches();
        return safe ? candidate : DEFAULT_RETURN_PATH;
    }

    private boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    private ResponseEntity<Void> redirect(String url) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url)).build();
    }
}
