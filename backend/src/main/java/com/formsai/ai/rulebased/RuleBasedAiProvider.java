package com.formsai.ai.rulebased;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.ai.AiContext;
import com.formsai.ai.AiProvider;
import com.formsai.common.Json;
import com.formsai.form.FormSchema;
import com.formsai.sheet.SheetAction;
import com.formsai.sheet.SheetTable;
import com.formsai.suggestion.SuggestionSet.Suggestion;
import java.util.List;
import java.util.Map;

public final class RuleBasedAiProvider implements AiProvider {

    private final FormTopics topics = new FormTopics();
    private final FormDesigner designer = new FormDesigner(topics);
    private final SuggestionAdvisor advisor = new SuggestionAdvisor(topics);

    @Override
    public JsonNode classifyIntent(String message, AiContext context) {
        return Json.toTree(Map.of("intent", IntentClassifier.classify(message, context)));
    }

    @Override
    public JsonNode generateForm(String instruction, FormSchema basis, AiContext context) {
        return Json.toTree(basis == null ? designer.design(instruction) : designer.redesign(instruction, basis));
    }

    @Override
    public JsonNode planFormOperations(String instruction, FormSchema form, AiContext context) {
        return Json.toTree(OperationPlanner.plan(instruction, form));
    }

    @Override
    public JsonNode suggestQuestions(String instruction, List<String> excludedTitles, AiContext context) {
        return Json.toTree(advisor.suggest(instruction, excludedTitles, context));
    }

    @Override
    public JsonNode selectSuggestions(String message, List<Suggestion> suggestions) {
        return Json.toTree(advisor.select(message, suggestions));
    }

    @Override
    public JsonNode planSheetAction(String instruction, SheetAction.Kind kind, AiContext context) {
        return Json.toTree(SheetPlanner.plan(instruction, kind, context.currentSpreadsheet()));
    }

    @Override
    public String summarizeSheetData(String instruction, String spreadsheetTitle, SheetTable table, String label) {
        return SheetPlanner.summarize(spreadsheetTitle, table, label);
    }

    @Override
    public String reply(String message, AiContext context) {
        return CannedReplies.replyTo(message, context.currentForm() != null);
    }
}
