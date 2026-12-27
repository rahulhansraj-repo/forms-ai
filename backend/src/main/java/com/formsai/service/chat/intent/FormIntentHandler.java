package com.formsai.service.chat.intent;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.exception.AiException;
import com.formsai.exception.ValidationException;
import com.formsai.model.chat.ChatIntent;
import com.formsai.model.form.FormOperation;
import com.formsai.model.form.FormSchema;
import com.formsai.model.form.FormVersion.Source;
import com.formsai.model.form.VersionedDraft;
import com.formsai.service.ai.AiOutput;
import com.formsai.service.ai.AiProvider;
import com.formsai.service.ai.AiSchemas;
import com.formsai.service.form.FormService;
import com.formsai.service.form.FormValidator;
import com.formsai.service.suggestion.SuggestionService;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class FormIntentHandler implements IntentHandler {

    private final AiProvider ai;
    private final FormValidator validator;
    private final FormService forms;
    private final SuggestionService suggestions;

    FormIntentHandler(AiProvider ai, FormValidator validator, FormService forms, SuggestionService suggestions) {
        this.ai = ai;
        this.validator = validator;
        this.forms = forms;
        this.suggestions = suggestions;
    }

    @Override
    public Set<ChatIntent> intents() {
        return Set.of(ChatIntent.CREATE_FORM, ChatIntent.MODIFY_FORM, ChatIntent.REGENERATE_FORM);
    }

    @Override
    public IntentOutcome handle(String message, IntentDecision decision, ChatContext context) {
        return switch (decision.intent()) {
            case CREATE_FORM -> create(message, context);
            case REGENERATE_FORM -> regenerate(message, context);
            default -> modify(message, context);
        };
    }

    private IntentOutcome create(String message, ChatContext context) {
        FormSchema form = generate(message, null, context);
        VersionedDraft created = forms.createDraft(context.userId(), context.conversationId(), form, Source.AI);
        suggestions.closeOpen(context.conversationId());
        return IntentOutcome.draftChanged(ChatIntent.CREATE_FORM, FormReplies.created(created.version().schema()), created);
    }

    private IntentOutcome regenerate(String message, ChatContext context) {
        VersionedDraft draft = context.draft();
        FormSchema form = generate(message, draft.version().schema(), context);
        VersionedDraft regenerated = forms.commitVersion(draft.draft().id(), draft.version().id(), form, Source.REGENERATION);
        return IntentOutcome.draftChanged(ChatIntent.REGENERATE_FORM, FormReplies.regenerated(regenerated.version()), regenerated);
    }

    private IntentOutcome modify(String message, ChatContext context) {
        VersionedDraft draft = context.draft();
        FormSchema before = draft.version().schema();
        JsonNode plan = AiOutput.parse(AiSchemas.OPERATION_PLAN, ai.planFormOperations(message, before, context.ai()), "form changes");
        if (plan.path("operations").isEmpty()) {
            return IntentOutcome.clarify(plan.path("clarificationQuestion").asText(Clarifications.FORM_CHANGE_UNCLEAR));
        }
        List<FormOperation> operations;
        FormSchema after;
        try {
            operations = validator.parseOperations(plan.path("operations"));
            after = validator.apply(before, operations);
        } catch (ValidationException error) {
            throw AiException.rejected("The AI proposed form changes that could not be applied.", error.details());
        }
        if (after.equals(before)) {
            return IntentOutcome.reply(ChatIntent.MODIFY_FORM, FormReplies.UNCHANGED);
        }
        VersionedDraft changed = forms.commitVersion(draft.draft().id(), draft.version().id(), after, Source.AI);
        return IntentOutcome.draftChanged(ChatIntent.MODIFY_FORM,
                FormReplies.modified(new FormChangeSummary(before).describe(operations), changed.version()), changed);
    }

    private FormSchema generate(String message, FormSchema basis, ChatContext context) {
        JsonNode output = ai.generateForm(message, basis, context.ai());
        try {
            return validator.fromBlueprint(AiOutput.sanitize(output));
        } catch (ValidationException error) {
            throw AiException.rejected("The AI generated a form that could not be used.", error.details());
        }
    }
}
