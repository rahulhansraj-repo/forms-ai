package com.formsai.repository;

import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.model.auth.Session;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SessionRepository {

    private static final String COLUMNS = "id, user_id, token_hash, expires_at, created_at";

    private static final RowMapper<Session> MAPPER = (row, index) -> new Session(
            uuid(row, "id"), uuid(row, "user_id"), row.getString("token_hash"),
            instant(row, "expires_at"), instant(row, "created_at"));

    private final JdbcTemplate jdbc;

    public SessionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Session session) {
        jdbc.update("INSERT INTO sessions (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?)",
                session.id(), session.userId(), session.tokenHash(),
                timestamp(session.expiresAt()), timestamp(session.createdAt()));
    }

    public Optional<Session> findByTokenHash(String tokenHash) {
        return jdbc.query("SELECT " + COLUMNS + " FROM sessions WHERE token_hash = ?", MAPPER, tokenHash)
                .stream().findFirst();
    }

    public void delete(UUID id) {
        jdbc.update("DELETE FROM sessions WHERE id = ?", id);
    }

    public void deleteOthers(UUID userId, UUID keptSessionId) {
        jdbc.update("DELETE FROM sessions WHERE user_id = ? AND id <> ?", userId, keptSessionId);
    }
}
