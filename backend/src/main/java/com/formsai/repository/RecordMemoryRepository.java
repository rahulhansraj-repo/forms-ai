package com.formsai.repository;

import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.model.sheet.RecordMemory;
import com.formsai.util.Json;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RecordMemoryRepository {

    private static final RowMapper<RecordMemory> MAPPER = (row, index) -> new RecordMemory(
            uuid(row, "conversation_id"), uuid(row, "user_id"), uuid(row, "spreadsheet_id"),
            Json.read(row.getString("subject"), RecordMemory.KnownRecord.class),
            Json.read(row.getString("pending"), RecordMemory.PendingRequest.class), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public RecordMemoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<RecordMemory> find(UUID conversationId, UUID spreadsheetId) {
        return jdbc.query("SELECT conversation_id, user_id, spreadsheet_id, subject, pending, updated_at"
                + " FROM sheet_record_contexts WHERE conversation_id = ? AND spreadsheet_id = ?",
                MAPPER, conversationId, spreadsheetId).stream().findFirst();
    }

    public void save(RecordMemory memory) {
        jdbc.update("""
                INSERT INTO sheet_record_contexts (conversation_id, user_id, spreadsheet_id, subject, pending, updated_at)
                VALUES (?, ?, ?, ?::jsonb, ?::jsonb, ?)
                ON CONFLICT (conversation_id) DO UPDATE SET spreadsheet_id = EXCLUDED.spreadsheet_id,
                    subject = EXCLUDED.subject, pending = EXCLUDED.pending, updated_at = EXCLUDED.updated_at""",
                memory.conversationId(), memory.userId(), memory.spreadsheetId(), Json.write(memory.subject()),
                Json.write(memory.pending()), timestamp(memory.updatedAt()));
    }
}
