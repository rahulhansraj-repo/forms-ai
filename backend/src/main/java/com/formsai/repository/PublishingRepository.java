package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.model.publishing.CreatedGoogleForm;
import com.formsai.model.publishing.PublishJob;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class PublishingRepository {

    private static final String JOB_COLUMNS = "id, draft_id, version_id, status, current_step, error, created_at, updated_at";
    private static final String FORM_COLUMNS =
            "id, draft_id, version_id, google_form_id, responder_url, edit_url, status, created_at, updated_at";

    private static final RowMapper<PublishJob> JOB_MAPPER = (row, index) -> new PublishJob(
            uuid(row, "id"), uuid(row, "draft_id"), uuid(row, "version_id"), enumValue(row, "status", PublishJob.Status.class),
            enumValue(row, "current_step", PublishJob.Step.class), row.getString("error"),
            instant(row, "created_at"), instant(row, "updated_at"));

    private static final RowMapper<CreatedGoogleForm> FORM_MAPPER = (row, index) -> new CreatedGoogleForm(
            uuid(row, "id"), uuid(row, "draft_id"), uuid(row, "version_id"), row.getString("google_form_id"),
            row.getString("responder_url"), row.getString("edit_url"),
            enumValue(row, "status", CreatedGoogleForm.Status.class), instant(row, "created_at"), instant(row, "updated_at"));

    private final JdbcTemplate jdbc;

    public PublishingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertJob(PublishJob job) {
        try {
            jdbc.update("INSERT INTO publish_jobs (" + JOB_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    job.id(), job.draftId(), job.versionId(), job.status().name(), job.currentStep().name(), job.error(),
                    timestamp(job.createdAt()), timestamp(job.updatedAt()));
        } catch (DuplicateKeyException error) {
            throw alreadyRunning();
        }
    }

    public void updateJob(PublishJob job) {
        jdbc.update("UPDATE publish_jobs SET status = ?, current_step = ?, error = ?, updated_at = ? WHERE id = ?",
                job.status().name(), job.currentStep().name(), job.error(), timestamp(job.updatedAt()), job.id());
    }

    public Optional<PublishJob> findLatestJob(UUID draftId) {
        return jdbc.query("SELECT " + JOB_COLUMNS + " FROM publish_jobs WHERE draft_id = ?"
                + " ORDER BY created_at DESC, id DESC LIMIT 1", JOB_MAPPER, draftId).stream().findFirst();
    }

    public Optional<PublishJob> findRunningJob(UUID versionId) {
        return jdbc.query("SELECT " + JOB_COLUMNS + " FROM publish_jobs WHERE version_id = ? AND status = 'RUNNING' LIMIT 1",
                JOB_MAPPER, versionId).stream().findFirst();
    }

    public void insertForm(CreatedGoogleForm form) {
        jdbc.update("INSERT INTO created_forms (" + FORM_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                form.id(), form.draftId(), form.versionId(), form.googleFormId(), form.responderUrl(), form.editUrl(),
                form.status().name(), timestamp(form.createdAt()), timestamp(form.updatedAt()));
    }

    public void updateForm(CreatedGoogleForm form) {
        jdbc.update("UPDATE created_forms SET responder_url = ?, edit_url = ?, status = ?, updated_at = ? WHERE id = ?",
                form.responderUrl(), form.editUrl(), form.status().name(), timestamp(form.updatedAt()), form.id());
    }

    public Optional<CreatedGoogleForm> findForm(UUID versionId) {
        return jdbc.query("SELECT " + FORM_COLUMNS + " FROM created_forms WHERE version_id = ?", FORM_MAPPER, versionId)
                .stream().findFirst();
    }

    public static AppException alreadyRunning() {
        return new AppException(ErrorCode.PUBLISH_IN_PROGRESS, "This form is already being created in Google Forms.");
    }
}
