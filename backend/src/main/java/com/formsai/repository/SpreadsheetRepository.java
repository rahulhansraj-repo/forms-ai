package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.fasterxml.jackson.core.type.TypeReference;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.util.Json;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SpreadsheetRepository {

    private static final String COLUMNS = "id, user_id, conversation_id, google_spreadsheet_id, url, title, tabs, origin,"
            + " activated_at, created_at, updated_at";
    private static final String MOST_RECENT_FIRST = " ORDER BY activated_at DESC, created_at DESC, id DESC";
    private static final RowMapper<Spreadsheet> MAPPER = (row, index) -> new Spreadsheet(
            uuid(row, "id"), uuid(row, "user_id"), uuid(row, "conversation_id"), row.getString("google_spreadsheet_id"),
            row.getString("url"), row.getString("title"),
            Json.read(row.getString("tabs"), new TypeReference<List<Spreadsheet.Tab>>() {
            }),
            enumValue(row, "origin", Spreadsheet.Origin.class), instant(row, "activated_at"),
            instant(row, "created_at"), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public SpreadsheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Spreadsheet spreadsheet) {
        jdbc.update("INSERT INTO spreadsheets (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?)",
                spreadsheet.id(), spreadsheet.userId(), spreadsheet.conversationId(), spreadsheet.googleSpreadsheetId(),
                spreadsheet.url(), spreadsheet.title(), Json.write(spreadsheet.tabs()), spreadsheet.origin().name(),
                timestamp(spreadsheet.activatedAt()), timestamp(spreadsheet.createdAt()), timestamp(spreadsheet.updatedAt()));
    }

    public void update(Spreadsheet spreadsheet) {
        jdbc.update("UPDATE spreadsheets SET url = ?, title = ?, tabs = ?::jsonb, activated_at = ?, updated_at = ? WHERE id = ?",
                spreadsheet.url(), spreadsheet.title(), Json.write(spreadsheet.tabs()),
                timestamp(spreadsheet.activatedAt()), timestamp(spreadsheet.updatedAt()), spreadsheet.id());
    }

    public Optional<Spreadsheet> findOwned(UUID id, UUID userId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM spreadsheets WHERE id = ? AND user_id = ?", MAPPER, id, userId)
                .stream().findFirst();
    }

    public List<Spreadsheet> findByIds(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of()
                : jdbc.query("SELECT " + COLUMNS + " FROM spreadsheets WHERE id = ANY(?)", Sql.uuidArray(ids), MAPPER);
    }

    public List<Spreadsheet> listByConversation(UUID conversationId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM spreadsheets WHERE conversation_id = ?" + MOST_RECENT_FIRST,
                MAPPER, conversationId);
    }

    public Optional<Spreadsheet> findActive(UUID conversationId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM spreadsheets WHERE conversation_id = ?" + MOST_RECENT_FIRST
                + " LIMIT 1", MAPPER, conversationId).stream().findFirst();
    }

    public Optional<Spreadsheet> findInConversation(UUID conversationId, String googleSpreadsheetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM spreadsheets WHERE conversation_id = ? AND google_spreadsheet_id = ?",
                MAPPER, conversationId, googleSpreadsheetId).stream().findFirst();
    }
}
