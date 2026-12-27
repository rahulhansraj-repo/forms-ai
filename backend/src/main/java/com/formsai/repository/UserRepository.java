package com.formsai.repository;

import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.model.auth.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private static final String COLUMNS = "id, first_name, last_name, email, password_hash, created_at, updated_at";

    private static final RowMapper<User> MAPPER = (row, index) -> new User(
            uuid(row, "id"), row.getString("first_name"), row.getString("last_name"), row.getString("email"),
            row.getString("password_hash"), instant(row, "created_at"), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(User user) {
        try {
            jdbc.update("INSERT INTO users (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?)",
                    user.id(), user.firstName(), user.lastName(), user.email(), user.passwordHash(),
                    timestamp(user.createdAt()), timestamp(user.updatedAt()));
        } catch (DuplicateKeyException error) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_REGISTERED, "An account with this email already exists.");
        }
    }

    public void update(User user) {
        jdbc.update("UPDATE users SET first_name = ?, last_name = ?, password_hash = ?, updated_at = ? WHERE id = ?",
                user.firstName(), user.lastName(), user.passwordHash(), timestamp(user.updatedAt()), user.id());
    }

    public Optional<User> findById(UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public Optional<User> findByEmail(String email) {
        return jdbc.query("SELECT " + COLUMNS + " FROM users WHERE email = ?", MAPPER, email).stream().findFirst();
    }
}
