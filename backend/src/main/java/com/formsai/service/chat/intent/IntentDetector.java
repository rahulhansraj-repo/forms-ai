package com.formsai.service.chat.intent;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.model.chat.ChatIntent;
import com.formsai.model.sheet.SheetSession;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.model.sheet.SpreadsheetLink;
import com.formsai.service.ai.AiOutput;
import com.formsai.service.ai.AiProvider;
import com.formsai.service.ai.AiSchemas;
import com.formsai.service.sheet.record.RecordQuestionParser;
import com.formsai.service.sheet.record.RecordRequestParser;
import com.formsai.util.Json;
import com.formsai.util.Text;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class IntentDetector {

    private static final Set<String> AFFIRMATIONS = Set.of("ok", "okay", "okey", "k", "kk", "sure", "yes", "yeah", "yep", "yup",
            "ya", "alright", "all right", "fine", "cool", "great", "nice", "perfect", "sounds good", "looks good", "go ahead",
            "do it", "please do", "yes please", "ok sure", "okay sure", "sure thing", "of course", "absolutely", "definitely");

    private record Classification(ChatIntent intent, String clarificationQuestion) {
    }

    private final AiProvider ai;

    IntentDetector(AiProvider ai) {
        this.ai = ai;
    }

    IntentDecision detect(String message, ChatContext context) {
        if (SpreadsheetLink.findIn(message).isPresent()) {
            return IntentDecision.of(ChatIntent.LINK_SHEET);
        }
        if (context.sheets().hasSpreadsheet()) {
            SheetSession sheets = context.sheets();
            Spreadsheet spreadsheet = sheets.spreadsheet();
            List<String> headers = spreadsheet.allHeaders();
            if (RecordRequestParser.isRecordRequest(message, headers, sheets.memory(), context.hasDraft())) {
                return IntentDecision.of(ChatIntent.MODIFY_SHEET);
            }
            if (RecordQuestionParser.isRecordQuestion(message, headers, spreadsheet.tabTitles())) {
                return IntentDecision.of(ChatIntent.READ_SHEET);
            }
        }
        return isBareAffirmation(message) ? interpretAffirmation(context) : classify(message, context);
    }

    private static IntentDecision interpretAffirmation(ChatContext context) {
        if (context.openSuggestions() == null) {
            return IntentDecision.clarify(context.hasDraft()
                    ? Clarifications.AFFIRMATION_WITH_DRAFT : Clarifications.AFFIRMATION_WITHOUT_DRAFT);
        }
        return context.openSuggestions().awaitsConfirmation() ? IntentDecision.acceptAll()
                : IntentDecision.confirmSuggestions(
                        Clarifications.confirmSuggestions(context.openSuggestions().suggestions().size()));
    }

    private IntentDecision classify(String message, ChatContext context) {
        JsonNode output = AiOutput.parse(AiSchemas.INTENT, ai.classifyIntent(message, context.ai()), "intent classification");
        Classification answer = Json.convert(output, Classification.class);
        String problem = switch (answer.intent()) {
            case MODIFY_FORM, REGENERATE_FORM -> context.hasDraft() ? null : Clarifications.NO_DRAFT;
            case MODIFY_SHEET, READ_SHEET -> context.sheets().hasSpreadsheet() ? null : Clarifications.NO_SPREADSHEET;
            case ACCEPT_SUGGESTIONS -> context.openSuggestions() == null ? Clarifications.NO_SUGGESTIONS : null;
            case CLARIFICATION_REQUIRED -> answer.clarificationQuestion() == null
                    ? Clarifications.GENERAL : answer.clarificationQuestion();
            default -> null;
        };
        return problem == null ? IntentDecision.of(answer.intent()) : IntentDecision.clarify(problem);
    }

    private static boolean isBareAffirmation(String message) {
        return AFFIRMATIONS.contains(Text.lower(message).replaceAll("[^a-z]+", " ").trim());
    }
}
