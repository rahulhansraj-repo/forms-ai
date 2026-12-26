package com.formsai.form;

import com.formsai.form.DraftView.VersionView;
import com.formsai.form.FormService.VersionedDraft;
import com.formsai.publishing.PublishingService;
import org.springframework.stereotype.Component;

@Component
public class DraftViews {

    private final FormService forms;
    private final PublishingService publishing;

    public DraftViews(FormService forms, PublishingService publishing) {
        this.forms = forms;
        this.publishing = publishing;
    }

    public DraftView describe(VersionedDraft versioned) {
        FormDraft draft = versioned.draft();
        return new DraftView(draft.id(), draft.conversationId(), draft.title(), draft.status(),
                VersionView.of(versioned.version()), publishing.describeLatest(draft.id()).orElse(null), draft.updatedAt());
    }

    DraftView describe(FormDraft draft) {
        return describe(new VersionedDraft(draft, forms.currentVersion(draft)));
    }
}
