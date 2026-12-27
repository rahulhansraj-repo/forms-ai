package com.formsai.service.form;

import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.model.form.FormDraft;
import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion;
import com.formsai.model.form.FormVersion.Source;
import com.formsai.model.form.VersionedDraft;
import com.formsai.pagination.Page;
import com.formsai.repository.FormRepository;
import com.formsai.util.AppClock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FormService {

    private final FormRepository forms;
    private final FormValidator validator;
    private final AppClock clock;

    public FormService(FormRepository forms, FormValidator validator, AppClock clock) {
        this.forms = forms;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public VersionedDraft createDraft(UUID userId, UUID conversationId, FormSchema form, Source source) {
        FormSchema schema = validator.validate(form);
        FormDraft draft = FormDraft.open(userId, conversationId, schema.title(), clock.now());
        forms.insertDraft(draft);
        return appendVersion(draft, schema, source, 1);
    }

    @Transactional
    public VersionedDraft commitVersion(UUID draftId, UUID baseVersionId, FormSchema form, Source source) {
        FormSchema schema = validator.validate(form);
        FormDraft draft = lockDraft(draftId);
        if (!draft.isCurrentVersion(baseVersionId)) {
            throw versionConflict("This draft has changed in the meantime. Reload to continue.", draft);
        }
        return appendVersion(draft, schema, source, forms.latestVersionNumber(draftId) + 1);
    }

    @Transactional
    public VersionedDraft edit(UUID userId, UUID draftId, UUID baseVersionId, List<FormOperation> operations) {
        FormDraft draft = requireOwned(draftId, userId);
        FormVersion base = requireVersion(draft, baseVersionId);
        return commitIfChanged(draft, base, validator.apply(base.schema(), operations));
    }

    @Transactional
    public VersionedDraft restore(UUID userId, UUID draftId, UUID baseVersionId, UUID restoreVersionId) {
        FormDraft draft = requireOwned(draftId, userId);
        FormVersion base = requireVersion(draft, baseVersionId);
        return commitIfChanged(draft, base, requireVersion(draft, restoreVersionId).schema());
    }

    public FormDraft requireOwned(UUID draftId, UUID userId) {
        return forms.findDraft(draftId).filter(draft -> draft.isOwnedBy(userId))
                .orElseThrow(() -> AppException.notFound("Form draft"));
    }

    public FormDraft lockDraft(UUID draftId) {
        return forms.lockDraft(draftId).orElseThrow(() -> AppException.notFound("Form draft"));
    }

    public FormVersion currentVersion(FormDraft draft) {
        return forms.findVersion(draft.currentVersionId()).orElseThrow(() -> AppException.notFound("Form version"));
    }

    public FormVersion requireVersion(FormDraft draft, UUID versionId) {
        return forms.findVersion(versionId).filter(version -> version.draftId().equals(draft.id()))
                .orElseThrow(() -> AppException.notFound("Form version"));
    }

    public Page<FormVersion> listVersions(UUID userId, UUID draftId, int limit, Integer before) {
        FormDraft draft = requireOwned(draftId, userId);
        return Page.fromOverfetch(forms.listVersions(draft.id(), limit + 1, before), limit,
                last -> String.valueOf(last.versionNumber()));
    }

    public static AppException versionConflict(String message, FormDraft draft) {
        Map<String, Object> details = new HashMap<>();
        details.put("currentVersionId", draft.currentVersionId());
        return new AppException(ErrorCode.VERSION_CONFLICT, message, details, null);
    }

    private VersionedDraft commitIfChanged(FormDraft draft, FormVersion base, FormSchema next) {
        return base.schema().equals(next)
                ? new VersionedDraft(draft, currentVersion(draft))
                : commitVersion(draft.id(), base.id(), next, Source.MANUAL);
    }

    private VersionedDraft appendVersion(FormDraft draft, FormSchema schema, Source source, int versionNumber) {
        Instant now = clock.now();
        FormVersion version = new FormVersion(UUID.randomUUID(), draft.id(), versionNumber, schema, source, now);
        forms.insertVersion(version);
        FormDraft updated = draft.adoptVersion(version, now);
        forms.updateDraft(updated);
        return new VersionedDraft(updated, version);
    }
}
