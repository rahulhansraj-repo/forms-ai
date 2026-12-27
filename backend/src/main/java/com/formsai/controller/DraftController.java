package com.formsai.controller;

import com.formsai.dto.request.CreateVersionRequest;
import com.formsai.dto.response.DraftResponse;
import com.formsai.dto.response.DraftView.VersionSummary;
import com.formsai.dto.response.DraftView.VersionView;
import com.formsai.dto.response.VersionResponse;
import com.formsai.exception.ValidationException;
import com.formsai.model.form.FormDraft;
import com.formsai.model.form.VersionedDraft;
import com.formsai.pagination.Page;
import com.formsai.pagination.PageLimit;
import com.formsai.security.CurrentUser;
import com.formsai.service.form.DraftViewService;
import com.formsai.service.form.FormService;
import com.formsai.service.form.FormValidator;
import jakarta.validation.Valid;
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

    private final FormService forms;
    private final FormValidator validator;
    private final DraftViewService views;

    public DraftController(FormService forms, FormValidator validator, DraftViewService views) {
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
    public DraftResponse createVersion(CurrentUser user, @PathVariable UUID draftId, @Valid @RequestBody CreateVersionRequest request) {
        if ((request.operations() == null) == (request.restoreVersionId() == null)) {
            throw new ValidationException("The request is not valid.");
        }
        VersionedDraft updated = request.operations() == null
                ? forms.restore(user.id(), draftId, request.baseVersionId(), request.restoreVersionId())
                : forms.edit(user.id(), draftId, request.baseVersionId(), validator.parseOperations(request.operations()));
        return new DraftResponse(views.describe(updated));
    }
}
