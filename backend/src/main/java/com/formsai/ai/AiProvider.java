package com.formsai.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.formsai.form.FormSchema;
import com.formsai.sheet.SheetAction;
import com.formsai.sheet.SheetTable;
import com.formsai.suggestion.SuggestionSet.Suggestion;
import java.util.List;

public interface AiProvider {

    JsonNode classifyIntent(String message, AiContext context);

    JsonNode generateForm(String instruction, FormSchema basis, AiContext context);

    JsonNode planFormOperations(String instruction, FormSchema form, AiContext context);

    JsonNode suggestQuestions(String instruction, List<String> excludedTitles, AiContext context);

    JsonNode selectSuggestions(String message, List<Suggestion> suggestions);

    JsonNode planSheetAction(String instruction, SheetAction.Kind kind, AiContext context);

    String summarizeSheetData(String instruction, String spreadsheetTitle, SheetTable table, String label);

    String reply(String message, AiContext context);
}
