package com.formsai.service.chat.intent;

import com.formsai.model.chat.ChatIntent;
import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormSchema.Question;
import com.formsai.model.form.FormSchema.Section;
import com.formsai.model.form.FormVersion.Source;
import com.formsai.model.form.QuestionInput;
import com.formsai.model.form.VersionedDraft;
import com.formsai.model.suggestion.SuggestionSet;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import com.formsai.service.form.FormService;
import com.formsai.service.form.FormValidator;
import com.formsai.service.suggestion.SuggestionService;
import com.formsai.service.suggestion.SuggestionService.Proposal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
class SuggestionIntentHandler implements IntentHandler {

    private final SuggestionService suggestions;
    private final FormService forms;
    private final FormValidator validator;

    SuggestionIntentHandler(SuggestionService suggestions, FormService forms, FormValidator validator) {
        this.suggestions = suggestions;
        this.forms = forms;
        this.validator = validator;
    }

    @Override
    public Set<ChatIntent> intents() {
        return Set.of(ChatIntent.SUGGEST_QUESTIONS, ChatIntent.ACCEPT_SUGGESTIONS);
    }

    @Override
    public IntentOutcome handle(String message, IntentDecision decision, ChatContext context) {
        return decision.intent() == ChatIntent.SUGGEST_QUESTIONS
                ? suggest(message, context) : accept(message, decision.acceptAllSuggestions(), context);
    }

    private IntentOutcome suggest(String message, ChatContext context) {
        Proposal proposal = suggestions.propose(message, context.ai());
        if (proposal.suggestions().isEmpty()) {
            return IntentOutcome.reply(ChatIntent.SUGGEST_QUESTIONS, FormReplies.NOTHING_NEW_TO_SUGGEST);
        }
        UUID draftId = context.hasDraft() ? context.draft().draft().id() : null;
        SuggestionSet opened = suggestions.open(context.conversationId(), draftId, proposal);
        return IntentOutcome.reply(ChatIntent.SUGGEST_QUESTIONS, FormReplies.suggestions(opened));
    }

    private IntentOutcome accept(String message, boolean acceptAll, ChatContext context) {
        SuggestionSet open = context.openSuggestions();
        List<QuestionInput> accepted = suggestions.select(message, open, acceptAll).stream().map(Suggestion::question).toList();
        if (accepted.isEmpty()) {
            return IntentOutcome.clarify(Clarifications.UNCLEAR_SELECTION);
        }
        VersionedDraft changed = context.hasDraft() ? addToDraft(context.draft(), accepted) : createDraft(context, open, accepted);
        suggestions.markAccepted(open);
        List<String> titles = accepted.stream().map(QuestionInput::title).toList();
        return IntentOutcome.draftChanged(ChatIntent.ACCEPT_SUGGESTIONS, context.hasDraft()
                ? FormReplies.suggestionsAdded(titles)
                : FormReplies.createdFromSuggestions(changed.version().schema(), titles), changed);
    }

    private VersionedDraft addToDraft(VersionedDraft draft, List<QuestionInput> accepted) {
        List<FormOperation> additions = accepted.stream()
                .<FormOperation>map(question -> new FormOperation.AddQuestion(question, null, null)).toList();
        FormSchema extended = validator.apply(draft.version().schema(), additions);
        return forms.commitVersion(draft.draft().id(), draft.version().id(), extended, Source.SUGGESTION_ACCEPTANCE);
    }

    private VersionedDraft createDraft(ChatContext context, SuggestionSet open, List<QuestionInput> accepted) {
        List<Question> questions = Stream.concat(open.baseQuestions().stream(), accepted.stream()).map(Question::create).toList();
        FormSchema form = new FormSchema(open.formTitle(), "", List.of(new Section(Section.newId(), "", "", questions)));
        return forms.createDraft(context.userId(), context.conversationId(), form, Source.SUGGESTION_ACCEPTANCE);
    }
}
