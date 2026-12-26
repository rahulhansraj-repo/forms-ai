package com.formsai.auth;

import static com.formsai.common.Sql.instant;
import static com.formsai.common.Sql.timestamp;
import static com.formsai.common.Sql.uuid;

import com.formsai.common.AppClock;
import com.formsai.common.SecretTokens;
import com.formsai.config.AppProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

@Service
public class SessionService {

    private record StoredSession(UUID id, UUID userId, Instant expiresAt) {
    }

    private static final RowMapper<StoredSession> MAPPER = (row, index) ->
            new StoredSession(uuid(row, "id"), uuid(row, "user_id"), instant(row, "expires_at"));

    private final JdbcTemplate jdbc;
    private final AppClock clock;
    private final Duration lifetime;

    public SessionService(JdbcTemplate jdbc, AppClock clock, AppProperties properties) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.lifetime = properties.sessionLifetime();
    }

    public String start(UUID userId) {
        String token = SecretTokens.generate();
        Instant now = clock.now();
        jdbc.update("INSERT INTO sessions (id, user_id, token_hash, expires_at, created_at) VALUES (?, ?, ?, ?, ?)",
                UUID.randomUUID(), userId, SecretTokens.digest(token), timestamp(now.plus(lifetime)), timestamp(now));
        return token;
    }

    public Optional<CurrentUser> resolve(String token) {
        Optional<StoredSession> session = find(token);
        if (session.isPresent() && !session.get().expiresAt().isAfter(clock.now())) {
            delete(session.get().id());
            return Optional.empty();
        }
        return session.map(active -> new CurrentUser(active.userId(), active.id()));
    }

    public void end(String token) {
        find(token).ifPresent(session -> delete(session.id()));
    }

    public void endOtherSessions(CurrentUser user) {
        jdbc.update("DELETE FROM sessions WHERE user_id = ? AND id <> ?", user.id(), user.sessionId());
    }

    private Optional<StoredSession> find(String token) {
        return jdbc.query("SELECT id, user_id, expires_at FROM sessions WHERE token_hash = ?", MAPPER, SecretTokens.digest(token))
                .stream().findFirst();
    }

    private void delete(UUID sessionId) {
        jdbc.update("DELETE FROM sessions WHERE id = ?", sessionId);
    }
}
