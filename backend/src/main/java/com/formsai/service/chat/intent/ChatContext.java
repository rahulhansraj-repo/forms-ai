package com.formsai.service.chat.intent;

import com.formsai.model.form.VersionedDraft;
import com.formsai.model.sheet.SheetSession;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.service.ai.AiContext;
import java.util.UUID;

public record ChatContext(UUID userId, UUID conversationId, VersionedDraft draft, SuggestionSet openSuggestions,
                          SheetSession sheets, AiContext ai) {

    boolean hasDraft() {
        return draft != null;
    }
}
