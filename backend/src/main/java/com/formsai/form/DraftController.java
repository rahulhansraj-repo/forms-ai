package com.formsai.form;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.auth.CurrentUser;
import com.formsai.common.Page;
import com.formsai.common.PageLimit;
import com.formsai.common.error.ValidationException;
import com.formsai.form.DraftView.VersionSummary;
import com.formsai.form.DraftView.VersionView;
import com.formsai.form.FormService.VersionedDraft;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/drafts/{draftId}")
public class DraftController {

    public record NewVersionRequest(@NotNull UUID baseVersionId, JsonNode operations, UUID restoreVersionId) {
    }

    public record DraftResponse(DraftView draft) {
    }

    public record VersionResponse(VersionView version) {
    }

    private final FormService forms;
    private final FormValidator validator;
    private final DraftViews views;

    public DraftController(FormService forms, FormValidator validator, DraftViews views) {
        this.forms = forms;
        this.validator = validator;
        this.views = views;
    }

    @GetMapping
    public DraftResponse get(CurrentUser user, @PathVariable UUID draftId) {
        return new DraftResponse(views.describe(forms.requireOwned(draftId, user.id())));
    }

    @GetMapping("/versions")
    public Page<VersionSummary> listVersions(CurrentUser user, @PathVariable UUID draftId,
                                             @RequestParam(defaultValue = "20") int limit,
                                             @RequestParam(required = false) Integer cursor) {
        return forms.listVersions(user.id(), draftId, PageLimit.require(limit), cursor).map(VersionSummary::of);
    }

    @GetMapping("/versions/{versionId}")
    public VersionResponse getVersion(CurrentUser user, @PathVariable UUID draftId, @PathVariable UUID versionId) {
        FormDraft draft = forms.requireOwned(draftId, user.id());
        return new VersionResponse(VersionView.of(forms.requireVersion(draft, versionId)));
    }

    @PostMapping("/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public DraftResponse createVersion(CurrentUser user, @PathVariable UUID draftId, @Valid @RequestBody NewVersionRequest request) {
        if ((request.operations() == null) == (request.restoreVersionId() == null)) {
            throw new ValidationException("The request is not valid.");
        }
        VersionedDraft updated = request.operations() == null
                ? forms.restore(user.id(), draftId, request.baseVersionId(), request.restoreVersionId())
                : forms.edit(user.id(), draftId, request.baseVersionId(), validator.parseOperations(request.operations()));
        return new DraftResponse(views.describe(updated));
    }
}
