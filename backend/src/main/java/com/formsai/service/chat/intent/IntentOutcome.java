package com.formsai.service.chat.intent;

import com.formsai.model.chat.ChatIntent;
import com.formsai.model.form.VersionedDraft;
import java.util.UUID;

public record IntentOutcome(ChatIntent intent, String reply, VersionedDraft changedDraft, UUID sheetActionId, boolean isSheetResult) {

    static IntentOutcome reply(ChatIntent intent, String text) {
        return new IntentOutcome(intent, text, null, null, false);
    }

    static IntentOutcome clarify(String question) {
        return reply(ChatIntent.CLARIFICATION_REQUIRED, question);
    }

    static IntentOutcome draftChanged(ChatIntent intent, String text, VersionedDraft draft) {
        return new IntentOutcome(intent, text, draft, null, false);
    }

    static IntentOutcome sheetAction(ChatIntent intent, String text, UUID actionId) {
        return new IntentOutcome(intent, text, null, actionId, false);
    }

    static IntentOutcome sheetResult(ChatIntent intent, String text, UUID actionId) {
        return new IntentOutcome(intent, text, null, actionId, true);
    }
}
