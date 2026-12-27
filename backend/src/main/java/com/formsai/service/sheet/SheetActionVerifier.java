package com.formsai.service.sheet;

import com.formsai.client.google.GoogleSheetsClient;
import com.formsai.client.google.GoogleSheetsClient.Snapshot;
import com.formsai.exception.SheetsException;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
class SheetActionVerifier {

    record WrittenRange(String range, List<List<String>> values) {
    }

    private enum Concern { TITLE, TABS, CONTENT }

    private record Finding(Concern concern, String problem) {
    }

    private static final int MAX_REPORTED_PROBLEMS = 3;

    private final GoogleSheetsClient sheets;

    SheetActionVerifier(GoogleSheetsClient sheets) {
        this.sheets = sheets;
    }

    void verify(String accessToken, List<SheetOperation> operations, Snapshot current, List<WrittenRange> writes) {
        List<String> problems = new ArrayList<>();
        for (int index = 0; index < operations.size(); index++) {
            Set<Concern> superseded = supersededBy(operations.subList(index + 1, operations.size()));
            check(operations.get(index), current).stream()
                    .filter(finding -> !superseded.contains(finding.concern()))
                    .forEach(finding -> problems.add(finding.problem()));
        }
        problems.addAll(checkWrites(accessToken, current.spreadsheetId(), writes));
        if (!problems.isEmpty()) {
            throw new SheetsException("Google Sheets did not confirm every change: "
                    + String.join("; ", problems.subList(0, Math.min(problems.size(), MAX_REPORTED_PROBLEMS))) + ".");
        }
    }

    private static Set<Concern> supersededBy(List<SheetOperation> laterOperations) {
        Set<Concern> concerns = EnumSet.noneOf(Concern.class);
        for (SheetOperation operation : laterOperations) {
            if (operation instanceof SheetOperation.RenameSpreadsheet) {
                concerns.add(Concern.TITLE);
            } else if (operation instanceof SheetOperation.RenameTab || operation instanceof SheetOperation.DeleteTab) {
                concerns.addAll(List.of(Concern.TABS, Concern.CONTENT));
            } else if (changesContent(operation)) {
                concerns.add(Concern.CONTENT);
            }
        }
        return concerns;
    }

    private static boolean changesContent(SheetOperation operation) {
        return operation instanceof SheetOperation.RangeWrite || operation instanceof SheetOperation.ClearRange
                || operation instanceof SheetOperation.InsertRows || operation instanceof SheetOperation.InsertColumns
                || operation instanceof SheetOperation.DeleteRows || operation instanceof SheetOperation.DeleteColumns
                || operation instanceof SheetOperation.SetHeaderRow || operation instanceof SheetOperation.SetFormula
                || operation instanceof SheetOperation.UpdateRecord;
    }

    private static List<Finding> check(SheetOperation operation, Snapshot current) {
        List<Tab> tabs = current.tabs();
        if (operation instanceof SheetOperation.CreateSpreadsheet creation) {
            return checkCreation(creation, current);
        }
        if (operation instanceof SheetOperation.RenameSpreadsheet rename) {
            return expect(current.title().equals(rename.title()), Concern.TITLE, "the spreadsheet title was not changed");
        }
        if (operation instanceof SheetOperation.AddTab added) {
            return expect(Tab.find(tabs, added.title()) != null, Concern.TABS, "the tab “" + added.title() + "” was not added");
        }
        if (operation instanceof SheetOperation.RenameTab rename) {
            return expect(tabs.stream().anyMatch(tab -> tab.title().equals(rename.newTitle())), Concern.TABS,
                    "the tab was not renamed to “" + rename.newTitle() + "”");
        }
        if (operation instanceof SheetOperation.DeleteTab deleted) {
            return expect(Tab.find(tabs, deleted.sheet()) == null, Concern.TABS, "the tab “" + deleted.sheet() + "” still exists");
        }
        if (operation instanceof SheetOperation.SetHeaderRow header) {
            Tab tab = Tab.findOrFirst(tabs, header.sheet());
            return expect(tab != null && hasHeaders(tab, header.headers()), Concern.CONTENT, "the header row is different");
        }
        return List.of();
    }

    private static List<Finding> checkCreation(SheetOperation.CreateSpreadsheet creation, Snapshot current) {
        List<Finding> findings = new ArrayList<>(
                expect(current.title().equals(creation.title()), Concern.TITLE, "the spreadsheet title is different"));
        for (SheetOperation.TabBlueprint blueprint : creation.tabs()) {
            Tab tab = current.tabs().stream().filter(candidate -> candidate.title().equals(blueprint.title())).findFirst().orElse(null);
            if (tab == null) {
                findings.add(new Finding(Concern.TABS, "the tab “" + blueprint.title() + "” is missing"));
            } else if (blueprint.headers() != null && !hasHeaders(tab, blueprint.headers())) {
                findings.add(new Finding(Concern.CONTENT, "the headers of “" + blueprint.title() + "” are different"));
            }
        }
        return findings;
    }

    private static List<Finding> expect(boolean confirmed, Concern concern, String problem) {
        return confirmed ? List.of() : List.of(new Finding(concern, problem));
    }

    private static boolean hasHeaders(Tab tab, List<String> headers) {
        return withoutTrailingBlanks(tab.headers()).equals(withoutTrailingBlanks(headers.stream().map(Text::trim).toList()));
    }

    private List<String> checkWrites(String accessToken, String spreadsheetId, List<WrittenRange> writes) {
        List<List<List<String>>> actual =
                sheets.readRanges(accessToken, spreadsheetId, writes.stream().map(WrittenRange::range).toList());
        return IntStream.range(0, writes.size())
                .filter(index -> !sameValues(index < actual.size() ? actual.get(index) : List.of(), writes.get(index).values()))
                .mapToObj(index -> "the values in " + writes.get(index).range() + " are different").toList();
    }

    private static boolean sameValues(List<List<String>> actual, List<List<String>> expected) {
        return withoutTrailingEmptyRows(actual).equals(withoutTrailingEmptyRows(expected));
    }

    private static List<List<String>> withoutTrailingEmptyRows(List<List<String>> rows) {
        List<List<String>> trimmed = rows.stream().map(SheetActionVerifier::withoutTrailingBlanks).toList();
        int size = trimmed.size();
        while (size > 0 && trimmed.get(size - 1).isEmpty()) {
            size--;
        }
        return trimmed.subList(0, size);
    }

    private static List<String> withoutTrailingBlanks(List<String> cells) {
        int size = cells.size();
        while (size > 0 && cells.get(size - 1).isEmpty()) {
            size--;
        }
        return cells.subList(0, size);
    }
}
