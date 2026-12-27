package com.formsai.client.google;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.client.HttpJsonClient;
import com.formsai.client.HttpJsonClient.Response;
import com.formsai.config.AppProperties;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.model.google.GoogleAccount;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class GoogleOAuthClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleOAuthClient.class);

    private static final String AUTHORIZATION_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_ENDPOINT = "https://oauth2.googleapis.com/revoke";
    private static final String USERINFO_ENDPOINT = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final List<String> SCOPES = List.of(
            "openid",
            "https://www.googleapis.com/auth/userinfo.email",
            "https://www.googleapis.com/auth/userinfo.profile",
            GoogleAccount.FORMS_SCOPE,
            GoogleAccount.SHEETS_SCOPE);

    public record TokenGrant(String accessToken, String refreshToken, long expiresInSeconds, List<String> scopes) {
    }

    public record Identity(String accountId, String email) {
    }

    private final AppProperties.Google settings;
    private final HttpJsonClient http;

    GoogleOAuthClient(AppProperties properties, HttpJsonClient http) {
        this.settings = properties.google();
        this.http = http;
    }

    public String authorizationUrl(String state) {
        requireConfigured();
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("client_id", settings.clientId());
        parameters.put("redirect_uri", settings.redirectUri());
        parameters.put("response_type", "code");
        parameters.put("scope", String.join(" ", SCOPES));
        parameters.put("access_type", "offline");
        parameters.put("prompt", "consent");
        parameters.put("include_granted_scopes", "true");
        parameters.put("state", state);
        return AUTHORIZATION_ENDPOINT + "?" + HttpJsonClient.formEncoded(parameters);
    }

    public TokenGrant exchangeCode(String code) {
        requireConfigured();
        Response response = http.postForm(TOKEN_ENDPOINT, Map.of(
                "code", code,
                "client_id", settings.clientId(),
                "client_secret", settings.clientSecret(),
                "redirect_uri", settings.redirectUri(),
                "grant_type", "authorization_code"));
        if (response.status() != 200) {
            logFailure("authorization code exchange", response);
            throw failed("Google authorization failed. Please try connecting again.");
        }
        return toGrant(response.body());
    }

    public TokenGrant refreshAccessToken(String refreshToken) {
        requireConfigured();
        Response response = http.postForm(TOKEN_ENDPOINT, Map.of(
                "refresh_token", refreshToken,
                "client_id", settings.clientId(),
                "client_secret", settings.clientSecret(),
                "grant_type", "refresh_token"));
        if (response.status() == 400 && response.body().path("error").asText().equals("invalid_grant")) {
            throw reconnectRequired();
        }
        if (response.status() != 200) {
            logFailure("access token refresh", response);
            throw failed("Google could not refresh your access. Please try again.");
        }
        return toGrant(response.body());
    }

    public Identity fetchIdentity(String accessToken) {
        Response response = http.get(USERINFO_ENDPOINT, accessToken);
        String accountId = response.body().path("sub").asText();
        String email = response.body().path("email").asText();
        if (response.status() != 200 || accountId.isEmpty() || !email.contains("@")) {
            logFailure("identity lookup", response);
            throw failed("Your Google account details could not be read.");
        }
        return new Identity(accountId, email);
    }

    public void revoke(String token) {
        Response response = http.postForm(REVOKE_ENDPOINT, Map.of("token", token));
        if (response.status() != 200) {
            logFailure("token revocation", response);
        }
    }

    public static GoogleAuthException reconnectRequired() {
        return new GoogleAuthException(ErrorCode.GOOGLE_RECONNECT_REQUIRED,
                "Your Google connection has expired. Please reconnect Google.");
    }

    private TokenGrant toGrant(JsonNode body) {
        String accessToken = body.path("access_token").asText();
        long expiresIn = body.path("expires_in").asLong();
        if (accessToken.isEmpty() || expiresIn <= 0) {
            throw failed("Google returned an unexpected authorization response.");
        }
        String refreshToken = body.path("refresh_token").asText();
        List<String> scopes = Arrays.stream(body.path("scope").asText().split(" ")).filter(scope -> !scope.isEmpty()).toList();
        return new TokenGrant(accessToken, refreshToken.isEmpty() ? null : refreshToken, expiresIn, scopes);
    }

    private void requireConfigured() {
        if (!settings.configured()) {
            throw failed("Google Forms connection is not configured on this server.");
        }
    }

    private GoogleAuthException failed(String message) {
        return new GoogleAuthException(ErrorCode.GOOGLE_OAUTH_FAILED, message);
    }

    private void logFailure(String operation, Response response) {
        log.warn("Google {} failed with status {} ({})", operation, response.status(),
                response.body().path("error").asText("unknown"));
    }
}
