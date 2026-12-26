package com.formsai.chat.intent;

import com.formsai.ai.AiContext;
import com.formsai.form.FormService.VersionedDraft;
import com.formsai.sheet.SheetSession;
import com.formsai.suggestion.SuggestionSet;
import java.util.UUID;

public record ChatContext(UUID userId, UUID conversationId, VersionedDraft draft, SuggestionSet openSuggestions,
                          SheetSession sheets, AiContext ai) {

    boolean hasDraft() {
        return draft != null;
    }
}
