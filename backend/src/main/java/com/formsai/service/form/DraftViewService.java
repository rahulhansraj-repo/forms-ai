package com.formsai.service.form;

import com.formsai.dto.response.DraftView;
import com.formsai.dto.response.DraftView.VersionView;
import com.formsai.model.form.FormDraft;
import com.formsai.model.form.VersionedDraft;
import com.formsai.service.publishing.PublishingService;
import org.springframework.stereotype.Service;

@Service
public class DraftViewService {

    private final FormService forms;
    private final PublishingService publishing;

    public DraftViewService(FormService forms, PublishingService publishing) {
        this.forms = forms;
        this.publishing = publishing;
    }

    public DraftView describe(VersionedDraft versioned) {
        FormDraft draft = versioned.draft();
        return new DraftView(draft.id(), draft.conversationId(), draft.title(), draft.status(),
                VersionView.of(versioned.version()), publishing.describeLatest(draft.id()).orElse(null), draft.updatedAt());
    }

    public DraftView describe(FormDraft draft) {
        return describe(new VersionedDraft(draft, forms.currentVersion(draft)));
    }
}
