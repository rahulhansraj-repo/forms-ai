package com.formsai.service.chat.intent;

import com.formsai.model.chat.ChatIntent;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetAction.Kind;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetOperation.UpdateRecord;
import com.formsai.model.sheet.SheetSession;
import com.formsai.service.sheet.SheetActionService;
import com.formsai.service.sheet.SheetActionService.ReadAttempt;
import com.formsai.service.sheet.SheetAssistant;
import com.formsai.service.sheet.record.RecordResult;
import com.formsai.service.sheet.record.RecordService;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class SheetIntentHandler implements IntentHandler {

    private final SheetAssistant assistant;
    private final SheetActionService actions;
    private final RecordService records;

    SheetIntentHandler(SheetAssistant assistant, SheetActionService actions, RecordService records) {
        this.assistant = assistant;
        this.actions = actions;
        this.records = records;
    }

    @Override
    public Set<ChatIntent> intents() {
        return Set.of(ChatIntent.CREATE_SHEET, ChatIntent.MODIFY_SHEET, ChatIntent.READ_SHEET);
    }

    @Override
    public IntentOutcome handle(String message, IntentDecision decision, ChatContext context) {
        SheetSession session = context.sheets();
        return switch (decision.intent()) {
            case CREATE_SHEET -> create(message, context);
            case MODIFY_SHEET -> records.prepareUpdate(message, session).map(result -> respond(result, session))
                    .orElseGet(() -> modify(message, context));
            default -> records.answer(message, session).map(result -> respond(result, session))
                    .orElseGet(() -> read(message, context));
        };
    }

    private IntentOutcome create(String message, ChatContext context) {
        SheetAssistant.Plan plan = assistant.plan(Kind.CREATE, message, context.ai());
        if (plan.needsClarification()) {
            return IntentOutcome.clarify(plan.clarificationQuestion());
        }
        SheetAction action = actions.prepare(context.sheets(), Kind.CREATE, plan.summary(), plan.operations());
        String title = Optional.ofNullable(action.plannedTitle()).orElse("Untitled spreadsheet");
        return IntentOutcome.sheetAction(ChatIntent.CREATE_SHEET, "I prepared the Google Sheet " + Text.quoted(title)
                + ". Review the steps below and click Create Google Sheet when it looks right. Nothing is created until you do.",
                action.id());
    }

    private IntentOutcome modify(String message, ChatContext context) {
        SheetSession session = context.sheets();
        SheetAssistant.Plan plan = assistant.plan(Kind.MODIFY, message, context.ai());
        if (plan.needsClarification()) {
            return IntentOutcome.clarify(plan.clarificationQuestion());
        }
        List<SheetOperation> operations = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        for (SheetOperation operation : plan.operations()) {
            if (!(operation instanceof UpdateRecord update)) {
                operations.add(operation);
                continue;
            }
            RecordResult result = records.prepareUpdate(update, session);
            if (!(result instanceof RecordResult.Update ready)) {
                return respond(result, session);
            }
            operations.add(ready.operation());
            notes.add(ready.note());
        }
        return proposeChange(session, plan.summary(), operations, notes);
    }

    private IntentOutcome read(String message, ChatContext context) {
        SheetAssistant.Plan plan = assistant.plan(Kind.READ, message, context.ai());
        if (plan.needsClarification()) {
            return IntentOutcome.clarify(plan.clarificationQuestion());
        }
        SheetAction action = actions.prepare(context.sheets(), Kind.READ, plan.summary(), plan.operations());
        ReadAttempt attempt = actions.readNow(action);
        String title = Text.quoted(context.sheets().spreadsheet().title());
        return switch (attempt.status()) {
            case SUCCEEDED -> IntentOutcome.sheetResult(ChatIntent.READ_SHEET, attempt.text(), action.id());
            case ACCESS_NEEDED -> IntentOutcome.sheetAction(ChatIntent.READ_SHEET, "I couldn't read " + title + " yet. "
                    + attempt.text() + " Use the button below once your Google account is ready.", action.id());
            case ALREADY_RUNNING -> IntentOutcome.sheetAction(ChatIntent.READ_SHEET, "This read of " + title
                    + " is already running. Click Read sheet if it does not finish.", action.id());
            case FAILED -> IntentOutcome.sheetAction(ChatIntent.READ_SHEET, "I couldn't read " + title + ". " + attempt.text()
                    + " Nothing in the spreadsheet was changed, so you can try again.", action.id());
        };
    }

    private IntentOutcome respond(RecordResult result, SheetSession session) {
        if (result instanceof RecordResult.Reply reply) {
            return reply.needsClarification()
                    ? IntentOutcome.clarify(reply.text()) : IntentOutcome.reply(ChatIntent.MODIFY_SHEET, reply.text());
        }
        if (result instanceof RecordResult.Answer answer) {
            SheetAction action = actions.saveAnswer(session, answer);
            return IntentOutcome.sheetResult(ChatIntent.READ_SHEET, answer.text(), action.id());
        }
        RecordResult.Update update = (RecordResult.Update) result;
        return proposeChange(session, "Updated " + update.operation().target().label() + ".",
                List.of(update.operation()), List.of(update.note()));
    }

    private IntentOutcome proposeChange(SheetSession session, String summary, List<SheetOperation> operations, List<String> notes) {
        SheetAction action = actions.prepare(session, Kind.MODIFY, summary, operations);
        String explanation = notes.isEmpty()
                ? "I prepared these changes to " + Text.quoted(session.spreadsheet().title()) + "." : String.join(" ", notes);
        String warning = action.isDestructive() ? " This removes data, so you will be asked to confirm." : "";
        return IntentOutcome.sheetAction(ChatIntent.MODIFY_SHEET,
                explanation + " Click Apply changes to update the Google Sheet." + warning, action.id());
    }
}
