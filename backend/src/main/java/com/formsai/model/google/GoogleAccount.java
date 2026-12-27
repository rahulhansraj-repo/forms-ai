package com.formsai.model.google;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record GoogleAccount(UUID id, UUID userId, String providerAccountId, String email, List<String> scopes,
                            String accessToken, String refreshToken, Instant tokenExpiresAt,
                            Instant createdAt, Instant updatedAt) {

    public static final String FORMS_SCOPE = "https://www.googleapis.com/auth/forms.body";
    public static final String SHEETS_SCOPE = "https://www.googleapis.com/auth/spreadsheets";
    private static final Duration EXPIRY_MARGIN = Duration.ofMinutes(1);

    public boolean canManageForms() {
        return scopes.contains(FORMS_SCOPE);
    }

    public boolean canManageSheets() {
        return scopes.contains(SHEETS_SCOPE);
    }

    public boolean hasUsableAccessToken(Instant now) {
        return tokenExpiresAt.minus(EXPIRY_MARGIN).isAfter(now);
    }

    public GoogleAccount withAccessToken(String newAccessToken, Instant expiresAt, Instant at) {
        return new GoogleAccount(id, userId, providerAccountId, email, scopes, newAccessToken, refreshToken, expiresAt,
                createdAt, at);
    }

    public GoogleAccount reconnectAs(GoogleAccount next, Instant at) {
        return new GoogleAccount(id, userId, next.providerAccountId, next.email, next.scopes, next.accessToken,
                next.refreshToken == null ? refreshToken : next.refreshToken, next.tokenExpiresAt, createdAt, at);
    }
}
