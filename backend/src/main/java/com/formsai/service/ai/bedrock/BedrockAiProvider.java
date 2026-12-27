package com.formsai.service.ai.bedrock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.TextNode;
import com.formsai.client.bedrock.BedrockClient;
import com.formsai.client.bedrock.BedrockClient.Prompt;
import com.formsai.client.bedrock.BedrockClient.ResponseFormat;
import com.formsai.model.form.FormSchema;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetTable;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import com.formsai.service.ai.AiContext;
import com.formsai.service.ai.AiProvider;
import com.formsai.service.ai.AiSchemas;
import com.formsai.util.Json;
import com.formsai.util.Text;
import com.formsai.validation.FormDefinitions;
import com.formsai.validation.Schema;
import com.formsai.validation.SheetDefinitions;
import java.util.List;
import java.util.regex.Pattern;

public class BedrockAiProvider implements AiProvider {

    private static final int STRUCTURED_MAX_TOKENS = 16384;
    private static final int REPLY_MAX_TOKENS = 4096;
    private static final Pattern CODE_FENCE = Pattern.compile("^```(?:json)?\\s*|\\s*```$");

    private final BedrockClient client;
    private final ModelFallback fallback;

    public BedrockAiProvider(BedrockClient client, ModelFallback fallback) {
        this.client = client;
        this.fallback = fallback;
    }

    @Override
    public JsonNode classifyIntent(String message, AiContext context) {
        return structured("intent_classification", AiSchemas.INTENT, Prompts.INTENT,
                Prompts.describe(context) + "\n\nLatest user message:\n" + message);
    }

    @Override
    public JsonNode generateForm(String instruction, FormSchema basis, AiContext context) {
        String basisText = basis == null ? "" : "\n\nBasis form to rework:\n" + Json.write(basis);
        return structured("form_generation", FormDefinitions.BLUEPRINT, Prompts.GENERATION,
                Prompts.describe(context.withoutForm()) + basisText + "\n\nRequest:\n" + instruction);
    }

    @Override
    public JsonNode planFormOperations(String instruction, FormSchema form, AiContext context) {
        return structured("form_operations", AiSchemas.DETAILED_OPERATION_PLAN, Prompts.MODIFICATION,
                Prompts.describe(context.withoutForm()) + "\n\nCurrent form:\n" + Json.write(form)
                        + "\n\nChange request:\n" + instruction);
    }

    @Override
    public JsonNode suggestQuestions(String instruction, List<String> excludedTitles, AiContext context) {
        String excluded = excludedTitles.isEmpty() ? "(none)" : String.join("; ", excludedTitles);
        return structured("question_suggestions", AiSchemas.SUGGESTIONS, Prompts.SUGGESTION,
                Prompts.describe(context) + "\n\nExcluded question titles: " + excluded + "\n\nRequest:\n" + instruction);
    }

    @Override
    public JsonNode selectSuggestions(String message, List<Suggestion> suggestions) {
        return structured("suggestion_selection", AiSchemas.SELECTION, Prompts.SELECTION,
                "Suggestions:\n" + Prompts.describe(suggestions) + "\n\nUser message:\n" + message);
    }

    @Override
    public JsonNode planSheetAction(String instruction, SheetAction.Kind kind, AiContext context) {
        return structured("google_sheets_plan", SheetDefinitions.PLAN, Prompts.sheetPlanning(kind),
                Prompts.describe(context.withoutForm()) + "\n\nRequest:\n" + instruction);
    }

    @Override
    public String summarizeSheetData(String instruction, String spreadsheetTitle, SheetTable table, String label) {
        return plainText("summarize sheet data", Prompts.SHEET_SUMMARY,
                Prompts.describe(table, label, spreadsheetTitle) + "\n\nRequest:\n" + instruction);
    }

    @Override
    public String reply(String message, AiContext context) {
        return plainText("reply", Prompts.REPLY, Prompts.describe(context) + "\n\nUser message:\n" + message);
    }

    private String plainText(String operation, String system, String message) {
        Prompt prompt = new Prompt(system, message, REPLY_MAX_TOKENS, null);
        return fallback.invoke(operation, model -> client.generate(model, prompt));
    }

    private JsonNode structured(String name, Schema schema, String system, String message) {
        Prompt prompt = new Prompt(system, message, STRUCTURED_MAX_TOKENS, new ResponseFormat(name, schema.toJsonSchema()));
        String answer = fallback.invoke(name, model -> client.generate(model, prompt));
        try {
            return Json.read(CODE_FENCE.matcher(Text.trim(answer)).replaceAll(""));
        } catch (IllegalArgumentException notJson) {
            return TextNode.valueOf(answer);
        }
    }
}
