package com.formsai.service.google;

import com.formsai.client.google.GoogleOAuthClient;
import com.formsai.client.google.GoogleOAuthClient.Identity;
import com.formsai.client.google.GoogleOAuthClient.TokenGrant;
import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.model.google.GoogleAccount;
import com.formsai.repository.GoogleAccountRepository;
import com.formsai.security.SecretTokens;
import com.formsai.util.AppClock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class GoogleAccountService {

    private static final Logger log = LoggerFactory.getLogger(GoogleAccountService.class);

    private final GoogleAccountRepository accounts;
    private final GoogleOAuthClient oauth;
    private final AppClock clock;

    GoogleAccountService(GoogleAccountRepository accounts, GoogleOAuthClient oauth, AppClock clock) {
        this.accounts = accounts;
        this.oauth = oauth;
        this.clock = clock;
    }

    public String authorizationUrl(String state) {
        return oauth.authorizationUrl(state);
    }

    public void connect(UUID userId, String code, String state, String expectedState) {
        if (expectedState == null || !SecretTokens.digest(state).equals(SecretTokens.digest(expectedState))) {
            throw new GoogleAuthException(ErrorCode.GOOGLE_OAUTH_FAILED,
                    "The Google authorization request could not be verified. Please try again.");
        }
        TokenGrant grant = oauth.exchangeCode(code);
        Identity identity = oauth.fetchIdentity(grant.accessToken());
        Instant now = clock.now();
        GoogleAccount candidate = new GoogleAccount(UUID.randomUUID(), userId, identity.accountId(), identity.email(),
                grant.scopes(), grant.accessToken(), grant.refreshToken(), now.plusSeconds(grant.expiresInSeconds()), now, now);
        if (!candidate.canManageForms()) {
            throw new GoogleAuthException(ErrorCode.GOOGLE_OAUTH_FAILED,
                    "Google Forms access was not granted. Please allow access to continue.");
        }
        accounts.save(accounts.findByUser(userId).map(existing -> existing.reconnectAs(candidate, now)).orElse(candidate));
    }

    public Optional<GoogleAccount> find(UUID userId) {
        return accounts.findByUser(userId);
    }

    public GoogleAccount requireConnected(UUID userId) {
        return find(userId).orElseThrow(() ->
                new GoogleAuthException(ErrorCode.GOOGLE_NOT_CONNECTED, "Connect your Google account to continue."));
    }

    public String accessTokenFor(UUID userId) {
        GoogleAccount account = requireConnected(userId);
        return account.hasUsableAccessToken(clock.now()) ? account.accessToken() : refresh(account);
    }

    public void disconnect(UUID userId) {
        Optional<GoogleAccount> account = accounts.findByUser(userId);
        if (account.isEmpty()) {
            return;
        }
        accounts.deleteByUser(userId);
        String refreshToken = account.get().refreshToken();
        try {
            oauth.revoke(refreshToken == null ? account.get().accessToken() : refreshToken);
        } catch (AppException error) {
            log.warn("Google token revocation failed after disconnect for user {}", userId, error);
        }
    }

    private String refresh(GoogleAccount account) {
        if (account.refreshToken() == null) {
            throw GoogleOAuthClient.reconnectRequired();
        }
        try {
            TokenGrant grant = oauth.refreshAccessToken(account.refreshToken());
            Instant now = clock.now();
            accounts.save(account.withAccessToken(grant.accessToken(), now.plusSeconds(grant.expiresInSeconds()), now));
            return grant.accessToken();
        } catch (GoogleAuthException error) {
            if (error.code() == ErrorCode.GOOGLE_RECONNECT_REQUIRED) {
                accounts.deleteByUser(account.userId());
            }
            throw error;
        }
    }
}
