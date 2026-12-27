package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.fasterxml.jackson.core.type.TypeReference;
import com.formsai.model.form.QuestionInput;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import com.formsai.util.Json;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SuggestionRepository {

    private static final String COLUMNS =
            "id, conversation_id, draft_id, status, form_title, base_questions, suggestions, created_at, updated_at";
    private static final String IS_OPEN = "status IN ('PENDING', 'CONFIRMATION_REQUESTED')";

    private static final RowMapper<SuggestionSet> MAPPER = (row, index) -> new SuggestionSet(
            uuid(row, "id"), uuid(row, "conversation_id"), uuid(row, "draft_id"),
            enumValue(row, "status", SuggestionSet.Status.class), row.getString("form_title"),
            Json.read(row.getString("base_questions"), new TypeReference<List<QuestionInput>>() {
            }),
            Json.read(row.getString("suggestions"), new TypeReference<List<Suggestion>>() {
            }),
            instant(row, "created_at"), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public SuggestionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(SuggestionSet set) {
        jdbc.update("INSERT INTO suggestion_sets (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?)",
                set.id(), set.conversationId(), set.draftId(), set.status().name(), set.formTitle(),
                Json.write(set.baseQuestions()), Json.write(set.suggestions()),
                timestamp(set.createdAt()), timestamp(set.updatedAt()));
    }

    public void update(SuggestionSet set) {
        jdbc.update("UPDATE suggestion_sets SET status = ?, updated_at = ? WHERE id = ?",
                set.status().name(), timestamp(set.updatedAt()), set.id());
    }

    public Optional<SuggestionSet> findLatestOpen(UUID conversationId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM suggestion_sets WHERE conversation_id = ? AND " + IS_OPEN
                + " ORDER BY created_at DESC, id DESC LIMIT 1", MAPPER, conversationId).stream().findFirst();
    }

    public void supersedeOpen(UUID conversationId, Instant at) {
        jdbc.update("UPDATE suggestion_sets SET status = 'SUPERSEDED', updated_at = ? WHERE conversation_id = ? AND " + IS_OPEN,
                timestamp(at), conversationId);
    }
}
