package com.formsai.service.ai;

import com.formsai.model.form.FormSchema;
import com.formsai.model.sheet.Spreadsheet.Origin;
import com.formsai.model.suggestion.SuggestionSet.Suggestion;
import java.util.List;
import java.util.Map;

public record AiContext(List<Turn> recentTurns, FormSchema currentForm, List<Suggestion> openSuggestions,
                        SpreadsheetSummary currentSpreadsheet, RecordSummary recentRecord) {

    public record Turn(boolean fromUser, String content) {
    }

    public record SpreadsheetSummary(String title, Origin origin, List<TabSummary> tabs) {
    }

    public record TabSummary(String title, int rowCount, int columnCount, List<String> headers) {
    }

    public record RecordSummary(String label, String tab, Map<String, String> identifiers) {
    }

    public AiContext withoutForm() {
        return new AiContext(recentTurns, null, openSuggestions, currentSpreadsheet, recentRecord);
    }
}
