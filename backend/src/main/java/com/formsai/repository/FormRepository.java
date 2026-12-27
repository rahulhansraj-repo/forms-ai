package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.model.form.FormDraft;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import com.formsai.util.Json;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class FormRepository {

    private static final String DRAFT_COLUMNS =
            "id, user_id, conversation_id, title, current_version_id, status, created_at, updated_at";
    private static final String VERSION_COLUMNS = "id, draft_id, version_number, schema, source, created_at";

    private static final RowMapper<FormDraft> DRAFT_MAPPER = (row, index) -> new FormDraft(
            uuid(row, "id"), uuid(row, "user_id"), uuid(row, "conversation_id"), row.getString("title"),
            uuid(row, "current_version_id"), enumValue(row, "status", FormDraft.Status.class),
            instant(row, "created_at"), instant(row, "updated_at"));

    private static final RowMapper<FormVersion> VERSION_MAPPER = (row, index) -> new FormVersion(
            uuid(row, "id"), uuid(row, "draft_id"), row.getInt("version_number"),
            Json.read(row.getString("schema"), FormSchema.class), enumValue(row, "source", FormVersion.Source.class),
            instant(row, "created_at"));

    private final JdbcTemplate jdbc;

    public FormRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertDraft(FormDraft draft) {
        jdbc.update("INSERT INTO form_drafts (" + DRAFT_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                draft.id(), draft.userId(), draft.conversationId(), draft.title(), draft.currentVersionId(),
                draft.status().name(), timestamp(draft.createdAt()), timestamp(draft.updatedAt()));
    }

    public void updateDraft(FormDraft draft) {
        jdbc.update("UPDATE form_drafts SET title = ?, current_version_id = ?, status = ?, updated_at = ? WHERE id = ?",
                draft.title(), draft.currentVersionId(), draft.status().name(), timestamp(draft.updatedAt()), draft.id());
    }

    public Optional<FormDraft> findDraft(UUID id) {
        return jdbc.query("SELECT " + DRAFT_COLUMNS + " FROM form_drafts WHERE id = ?", DRAFT_MAPPER, id)
                .stream().findFirst();
    }

    public Optional<FormDraft> lockDraft(UUID id) {
        return jdbc.query("SELECT " + DRAFT_COLUMNS + " FROM form_drafts WHERE id = ? FOR UPDATE", DRAFT_MAPPER, id)
                .stream().findFirst();
    }

    public Optional<FormDraft> findLatestDraft(UUID conversationId) {
        return jdbc.query("SELECT " + DRAFT_COLUMNS + " FROM form_drafts"
                        + " WHERE conversation_id = ? AND current_version_id IS NOT NULL"
                        + " ORDER BY created_at DESC, id DESC LIMIT 1", DRAFT_MAPPER, conversationId)
                .stream().findFirst();
    }

    public void insertVersion(FormVersion version) {
        try {
            jdbc.update("INSERT INTO form_versions (" + VERSION_COLUMNS + ") VALUES (?, ?, ?, ?::jsonb, ?, ?)",
                    version.id(), version.draftId(), version.versionNumber(), Json.write(version.schema()),
                    version.source().name(), timestamp(version.createdAt()));
        } catch (DuplicateKeyException error) {
            throw new AppException(ErrorCode.VERSION_CONFLICT, "This form was changed at the same time. Please try again.");
        }
    }

    public Optional<FormVersion> findVersion(UUID id) {
        return jdbc.query("SELECT " + VERSION_COLUMNS + " FROM form_versions WHERE id = ?", VERSION_MAPPER, id)
                .stream().findFirst();
    }

    public int latestVersionNumber(UUID draftId) {
        Integer latest = jdbc.queryForObject(
                "SELECT COALESCE(MAX(version_number), 0) FROM form_versions WHERE draft_id = ?", Integer.class, draftId);
        return latest == null ? 0 : latest;
    }

    public List<FormVersion> listVersions(UUID draftId, int limit, Integer before) {
        return jdbc.query("SELECT " + VERSION_COLUMNS + " FROM form_versions"
                        + " WHERE draft_id = ? AND version_number < ? ORDER BY version_number DESC LIMIT ?",
                VERSION_MAPPER, draftId, before == null ? Integer.MAX_VALUE : before, limit);
    }
}
