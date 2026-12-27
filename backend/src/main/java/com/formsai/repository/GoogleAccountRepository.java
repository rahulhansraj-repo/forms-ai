package com.formsai.repository;

import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.model.google.GoogleAccount;
import com.formsai.security.TokenEncryption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class GoogleAccountRepository {

    private static final String PROVIDER = "GOOGLE";

    private final JdbcTemplate jdbc;
    private final TokenEncryption encryption;

    public GoogleAccountRepository(JdbcTemplate jdbc, TokenEncryption encryption) {
        this.jdbc = jdbc;
        this.encryption = encryption;
    }

    public Optional<GoogleAccount> findByUser(UUID userId) {
        return jdbc.query("""
                SELECT id, user_id, provider_account_id, provider_account_email, scopes, access_token_encrypted,
                       refresh_token_encrypted, token_expires_at, created_at, updated_at
                FROM connected_accounts WHERE user_id = ? AND provider = ?""", this::toAccount, userId, PROVIDER)
                .stream().findFirst();
    }

    public void save(GoogleAccount account) {
        jdbc.update("""
                INSERT INTO connected_accounts (
                  id, user_id, provider, provider_account_id, provider_account_email, scopes,
                  access_token_encrypted, refresh_token_encrypted, token_expires_at, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, provider) DO UPDATE SET
                  provider_account_id = EXCLUDED.provider_account_id,
                  provider_account_email = EXCLUDED.provider_account_email,
                  scopes = EXCLUDED.scopes,
                  access_token_encrypted = EXCLUDED.access_token_encrypted,
                  refresh_token_encrypted = EXCLUDED.refresh_token_encrypted,
                  token_expires_at = EXCLUDED.token_expires_at,
                  updated_at = EXCLUDED.updated_at""",
                account.id(), account.userId(), PROVIDER, account.providerAccountId(), account.email(),
                String.join(" ", account.scopes()), encryption.encrypt(account.accessToken()),
                account.refreshToken() == null ? null : encryption.encrypt(account.refreshToken()),
                timestamp(account.tokenExpiresAt()), timestamp(account.createdAt()), timestamp(account.updatedAt()));
    }

    public void deleteByUser(UUID userId) {
        jdbc.update("DELETE FROM connected_accounts WHERE user_id = ? AND provider = ?", userId, PROVIDER);
    }

    private GoogleAccount toAccount(ResultSet row, int index) throws SQLException {
        String refreshToken = row.getString("refresh_token_encrypted");
        return new GoogleAccount(uuid(row, "id"), uuid(row, "user_id"), row.getString("provider_account_id"),
                row.getString("provider_account_email"),
                Arrays.stream(row.getString("scopes").split(" ")).filter(scope -> !scope.isEmpty()).toList(),
                encryption.decrypt(row.getString("access_token_encrypted")),
                refreshToken == null ? null : encryption.decrypt(refreshToken),
                instant(row, "token_expires_at"), instant(row, "created_at"), instant(row, "updated_at"));
    }
}
