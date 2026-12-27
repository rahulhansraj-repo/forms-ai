package com.formsai.service.sheet;

import static com.formsai.util.Text.plural;
import static com.formsai.util.Text.quoted;

import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetAction.Step;
import com.formsai.model.sheet.SheetTable;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.util.Text;
import java.util.List;
import java.util.stream.Collectors;

final class ActionWording {

    private static final int MAX_LISTED_STEPS = 3;

    private ActionWording() {
    }

    static String success(SheetAction action, Spreadsheet spreadsheet, String summary) {
        String text = success(action, spreadsheet);
        return summary == null ? text : text + "\n\nSummary: " + summary;
    }

    static String failure(String reason) {
        return "The Google Sheets action could not be completed. " + reason
                + " Nothing else was changed by Forms AI, so you can try again.";
    }

    private static String success(SheetAction action, Spreadsheet spreadsheet) {
        String title = quoted(spreadsheet.title());
        return switch (action.kind()) {
            case CREATE -> "Google Sheet created successfully. " + title + " is ready.";
            case LINK -> "Google Sheet connected successfully. " + title + " is now the active spreadsheet in this chat (tabs: "
                    + (spreadsheet.tabs().isEmpty() ? "none" : String.join(", ", spreadsheet.tabTitles())) + ").";
            case MODIFY -> "Google Sheet updated successfully. " + listed(SheetActionViewService.steps(action, spreadsheet));
            case READ -> read(action.table(), title);
        };
    }

    private static String read(SheetTable table, String title) {
        if (table == null) {
            return "Read " + title + ".";
        }
        if (table.describesStructure()) {
            return title + " has " + plural(table.values().size() - 1, "tab")
                    + ". The table below shows each tab with its size and header row from Google Sheets.";
        }
        return "Here is the data from " + title + ": " + new TableWording(table).summary()
                + ". The table below shows the exact values from Google Sheets.";
    }

    private static String listed(List<Step> steps) {
        String shown = steps.stream().limit(MAX_LISTED_STEPS)
                .map(step -> step.done() + (step.note() == null ? "" : " (" + Text.lower(step.note()) + ")") + ".")
                .collect(Collectors.joining(" "));
        int hidden = steps.size() - MAX_LISTED_STEPS;
        return hidden > 0 ? shown + " Plus " + plural(hidden, "more change") + "." : shown;
    }
}
