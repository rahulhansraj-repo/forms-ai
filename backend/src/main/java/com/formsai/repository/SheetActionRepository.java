package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.fasterxml.jackson.core.type.TypeReference;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.util.Json;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SheetActionRepository {

    private static final String COLUMNS = "id, user_id, conversation_id, spreadsheet_id, kind, summary, operations, status,"
            + " result, error, steps, created_at, updated_at";
    private static final RowMapper<SheetAction> MAPPER = (row, index) -> new SheetAction(
            uuid(row, "id"), uuid(row, "user_id"), uuid(row, "conversation_id"), uuid(row, "spreadsheet_id"),
            enumValue(row, "kind", SheetAction.Kind.class), row.getString("summary"),
            Json.read(row.getString("operations"), new TypeReference<List<SheetOperation>>() {
            }),
            enumValue(row, "status", SheetAction.Status.class),
            Json.read(row.getString("result"), SheetAction.Result.class), row.getString("error"),
            Json.read(row.getString("steps"), new TypeReference<List<SheetAction.Step>>() {
            }),
            instant(row, "created_at"), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public SheetActionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(SheetAction action) {
        jdbc.update("INSERT INTO sheet_actions (" + COLUMNS + ")"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?::jsonb, ?, ?::jsonb, ?, ?)",
                action.id(), action.userId(), action.conversationId(), action.spreadsheetId(), action.kind().name(),
                action.summary(), writeOperations(action.operations()), action.status().name(), Json.write(action.result()),
                action.error(), Json.write(action.steps()), timestamp(action.createdAt()), timestamp(action.updatedAt()));
    }

    public void update(SheetAction action) {
        jdbc.update("UPDATE sheet_actions SET spreadsheet_id = ?, status = ?, result = ?::jsonb, error = ?, updated_at = ?"
                        + " WHERE id = ?",
                action.spreadsheetId(), action.status().name(), Json.write(action.result()), action.error(),
                timestamp(action.updatedAt()), action.id());
    }

    public Optional<SheetAction> findOwned(UUID id, UUID userId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM sheet_actions WHERE id = ? AND user_id = ?", MAPPER, id, userId)
                .stream().findFirst();
    }

    public List<SheetAction> findByIds(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of()
                : jdbc.query("SELECT " + COLUMNS + " FROM sheet_actions WHERE id = ANY(?)", Sql.uuidArray(ids), MAPPER);
    }

    public Optional<SheetAction> claim(SheetAction action, Instant at, Instant staleBefore) {
        return jdbc.query("UPDATE sheet_actions SET status = 'RUNNING', error = NULL, updated_at = ?"
                        + " WHERE id = ? AND user_id = ? AND (status IN ('PENDING', 'FAILED')"
                        + " OR (status = 'RUNNING' AND updated_at < ?)) RETURNING " + COLUMNS,
                MAPPER, timestamp(at), action.id(), action.userId(), timestamp(staleBefore)).stream().findFirst();
    }

    private static String writeOperations(List<SheetOperation> operations) {
        return Json.write(operations.toArray(SheetOperation[]::new));
    }
}
