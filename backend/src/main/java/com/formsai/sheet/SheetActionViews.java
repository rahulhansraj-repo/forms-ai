package com.formsai.sheet;

import com.formsai.sheet.SheetAction.Step;
import com.formsai.sheet.operation.OperationDescriber;
import com.formsai.sheet.operation.SheetOperation.LinkExistingSpreadsheet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class SheetActionViews {

    private final SheetActionRepository actions;
    private final SpreadsheetRepository spreadsheets;

    SheetActionViews(SheetActionRepository actions, SpreadsheetRepository spreadsheets) {
        this.actions = actions;
        this.spreadsheets = spreadsheets;
    }

    public Map<UUID, SheetActionView> describeByIds(Collection<UUID> actionIds) {
        List<SheetAction> found = actions.findByIds(actionIds);
        List<UUID> spreadsheetIds = found.stream().map(SheetAction::spreadsheetId).filter(Objects::nonNull).distinct().toList();
        Map<UUID, Spreadsheet> spreadsheetsById = spreadsheets.findByIds(spreadsheetIds).stream()
                .collect(Collectors.toMap(Spreadsheet::id, Function.identity()));
        Map<UUID, SheetActionView> views = new HashMap<>();
        found.forEach(action -> views.put(action.id(), describe(action,
                action.spreadsheetId() == null ? null : spreadsheetsById.get(action.spreadsheetId()))));
        return views;
    }

    SheetActionView describe(SheetAction action) {
        return describe(action, action.spreadsheetId() == null ? null
                : spreadsheets.findOwned(action.spreadsheetId(), action.userId()).orElse(null));
    }

    SheetActionView describe(SheetAction action, Spreadsheet spreadsheet) {
        return new SheetActionView(action.id(), action.kind(), action.status(), title(action, spreadsheet), action.summary(),
                steps(action, spreadsheet), action.isDestructive(),
                spreadsheet == null ? null : spreadsheet.url(),
                spreadsheet == null ? null : spreadsheet.origin(),
                spreadsheet == null ? action.linkTarget().map(LinkExistingSpreadsheet::tabs).orElse(List.of()) : spreadsheet.tabTitles(),
                action.error(), SheetActionView.TableView.of(action.table()), action.updatedAt());
    }

    static List<Step> steps(SheetAction action, Spreadsheet spreadsheet) {
        return action.steps() != null ? action.steps()
                : OperationDescriber.describe(action.operations(), spreadsheet == null ? List.of() : spreadsheet.tabs());
    }

    private static String title(SheetAction action, Spreadsheet spreadsheet) {
        if (spreadsheet != null) {
            return spreadsheet.title();
        }
        return action.plannedTitle() == null ? "Google Sheet" : action.plannedTitle();
    }
}
