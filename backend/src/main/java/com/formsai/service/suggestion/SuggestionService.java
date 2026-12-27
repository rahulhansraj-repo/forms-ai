package com.formsai.service.suggestion;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.QuestionInput;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.model.suggestion.SuggestionSet.Status;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import com.formsai.repository.SuggestionRepository;
import com.formsai.service.ai.AiContext;
import com.formsai.service.ai.AiOutput;
import com.formsai.service.ai.AiProvider;
import com.formsai.service.ai.AiSchemas;
import com.formsai.util.AppClock;
import com.formsai.util.Json;
import com.formsai.util.Text;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SuggestionService {

    public record Proposal(String formTitle, List<QuestionInput> baseQuestions, List<QuestionInput> suggestions) {
    }

    private record Selection(List<String> acceptedIds) {
    }

    private final AiProvider ai;
    private final SuggestionRepository repository;
    private final AppClock clock;

    SuggestionService(AiProvider ai, SuggestionRepository repository, AppClock clock) {
        this.ai = ai;
        this.repository = repository;
        this.clock = clock;
    }

    public Optional<SuggestionSet> findOpen(UUID conversationId) {
        return repository.findLatestOpen(conversationId);
    }

    public Proposal propose(String instruction, AiContext context) {
        FormSchema form = context.currentForm();
        List<String> excluded = Stream.concat(
                form == null ? Stream.empty() : form.questions().map(Question::title),
                context.openSuggestions().stream().map(suggestion -> suggestion.question().title())).toList();
        JsonNode output = AiOutput.parse(AiSchemas.SUGGESTIONS, ai.suggestQuestions(instruction, excluded, context),
                "question suggestions");
        Proposal proposal = Json.convert(output, new TypeReference<>() {
        });
        return new Proposal(
                form == null ? proposal.formTitle() : form.title(),
                form != null && form.questionCount() > 0 ? List.of() : proposal.baseQuestions(),
                withoutDuplicates(proposal.suggestions(), excluded));
    }

    @Transactional
    public SuggestionSet open(UUID conversationId, UUID draftId, Proposal proposal) {
        List<Suggestion> numbered = IntStream.range(0, proposal.suggestions().size())
                .mapToObj(index -> new Suggestion("suggestion_" + (index + 1), proposal.suggestions().get(index)))
                .toList();
        Instant now = clock.now();
        SuggestionSet set = new SuggestionSet(UUID.randomUUID(), conversationId, draftId, Status.PENDING,
                proposal.formTitle(), proposal.baseQuestions(), numbered, now, now);
        repository.supersedeOpen(conversationId, clock.now());
        repository.insert(set);
        return set;
    }

    public List<Suggestion> select(String message, SuggestionSet set, boolean acceptAll) {
        if (acceptAll) {
            return set.suggestions();
        }
        JsonNode output = AiOutput.parse(AiSchemas.SELECTION, ai.selectSuggestions(message, set.suggestions()),
                "suggestion selection");
        return set.selectByIds(Json.convert(output, Selection.class).acceptedIds());
    }

    public void closeOpen(UUID conversationId) {
        repository.supersedeOpen(conversationId, clock.now());
    }

    public void markAccepted(SuggestionSet set) {
        repository.update(set.withStatus(Status.ACCEPTED, clock.now()));
    }

    public void settleConfirmation(SuggestionSet set, boolean confirmationRequested) {
        if (confirmationRequested) {
            repository.update(set.withStatus(Status.CONFIRMATION_REQUESTED, clock.now()));
        } else if (set.awaitsConfirmation()) {
            repository.update(set.withStatus(Status.PENDING, clock.now()));
        }
    }

    private List<QuestionInput> withoutDuplicates(List<QuestionInput> suggestions, List<String> excludedTitles) {
        Set<String> seen = new HashSet<>();
        excludedTitles.forEach(title -> seen.add(titleKey(title)));
        return suggestions.stream().filter(suggestion -> seen.add(titleKey(suggestion.title()))).toList();
    }

    private String titleKey(String title) {
        return Text.lower(title).replaceAll("[^a-z0-9]", "");
    }
}
