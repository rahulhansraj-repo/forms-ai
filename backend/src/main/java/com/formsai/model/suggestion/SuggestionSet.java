package com.formsai.model.suggestion;

import com.formsai.model.form.QuestionInput;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SuggestionSet(UUID id, UUID conversationId, UUID draftId, Status status, String formTitle,
                            List<QuestionInput> baseQuestions, List<Suggestion> suggestions,
                            Instant createdAt, Instant updatedAt) {

    public enum Status { PENDING, CONFIRMATION_REQUESTED, ACCEPTED, SUPERSEDED }

    public record Suggestion(String id, QuestionInput question) {
    }

    public boolean awaitsConfirmation() {
        return status == Status.CONFIRMATION_REQUESTED;
    }

    public List<Suggestion> selectByIds(List<String> ids) {
        Set<String> wanted = Set.copyOf(ids);
        return suggestions.stream().filter(suggestion -> wanted.contains(suggestion.id())).toList();
    }

    public SuggestionSet withStatus(Status newStatus, Instant at) {
        return new SuggestionSet(id, conversationId, draftId, newStatus, formTitle, baseQuestions, suggestions, createdAt, at);
    }
}
