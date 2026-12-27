package com.formsai.controller;

import com.formsai.config.AppProperties;
import com.formsai.dto.response.GoogleConnectionResponse;
import com.formsai.dto.response.GoogleConnectionView;
import com.formsai.security.CurrentUser;
import com.formsai.security.GoogleOAuthStateCookie;
import com.formsai.security.GoogleOAuthStateCookie.PendingAuthorization;
import com.formsai.security.SecretTokens;
import com.formsai.service.google.GoogleAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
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

    private static final String DEFAULT_RETURN_PATH = "/settings";
    private static final int MAX_RETURN_PATH_LENGTH = 200;
    private static final Pattern SAFE_RETURN_PATH = Pattern.compile("/(?!/)[A-Za-z0-9\\-._~/]*");

    private final GoogleAccountService accounts;
    private final GoogleOAuthStateCookie stateCookie;
    private final String frontendOrigin;

    public GoogleAccountController(GoogleAccountService accounts, GoogleOAuthStateCookie stateCookie, AppProperties properties) {
        this.accounts = accounts;
        this.stateCookie = stateCookie;
        this.frontendOrigin = properties.frontendOrigin();
    }

    @GetMapping("/auth/google")
    public ResponseEntity<Void> startAuthorization(@RequestParam(required = false) String returnTo, HttpServletResponse response) {
        String state = SecretTokens.generate();
        String url = accounts.authorizationUrl(state);
        stateCookie.write(response, new PendingAuthorization(state, safeReturnPath(returnTo)));
        return redirect(url);
    }

    @GetMapping("/auth/google/callback")
    public ResponseEntity<Void> finishAuthorization(CurrentUser user, @RequestParam(required = false) String code,
                                                    @RequestParam(required = false) String state,
                                                    @RequestParam(required = false) String error,
                                                    HttpServletRequest request, HttpServletResponse response) {
        PendingAuthorization pending = stateCookie.read(request);
        stateCookie.clear(response);
        boolean granted = isBlank(error) && !isBlank(code) && !isBlank(state);
        String status = granted ? connect(user, code, state, pending.state()) : "denied";
        return redirect(frontendOrigin + safeReturnPath(pending.returnTo()) + "?google=" + status);
    }

    @GetMapping("/integrations/google/status")
    public GoogleConnectionResponse status(CurrentUser user) {
        return new GoogleConnectionResponse(accounts.find(user.id())
                .map(GoogleConnectionView::of).orElse(GoogleConnectionView.DISCONNECTED));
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
