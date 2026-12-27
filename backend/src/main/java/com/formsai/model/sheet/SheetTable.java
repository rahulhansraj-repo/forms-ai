package com.formsai.model.sheet;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.ArrayList;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SheetTable(String range, List<List<String>> values, int totalRows, boolean truncated,
                         Boolean explicitRange, RecordRow record) {

    private static final String STRUCTURE_RANGE = "Spreadsheet structure";
    public static final int MAX_ROWS = 200;
    private static final int MAX_COLUMNS = 26;

    public record RecordRow(int row) {
    }

    public static SheetTable ofRange(String range, List<List<String>> values, boolean explicitRange) {
        List<List<String>> shown = values.stream().limit(MAX_ROWS)
                .map(row -> row.subList(0, Math.min(row.size(), MAX_COLUMNS))).toList();
        int widest = values.stream().mapToInt(List::size).max().orElse(0);
        return new SheetTable(range, shown, values.size(), values.size() > MAX_ROWS || widest > MAX_COLUMNS,
                explicitRange ? true : null, null);
    }

    public static SheetTable ofStructure(List<Spreadsheet.Tab> tabs) {
        List<List<String>> values = new ArrayList<>();
        values.add(List.of("Tab", "Rows", "Columns", "Header row"));
        tabs.forEach(tab -> values.add(List.of(tab.title(), String.valueOf(tab.rowCount()),
                String.valueOf(tab.columnCount()), String.join(", ", tab.headers()))));
        return new SheetTable(STRUCTURE_RANGE, values, values.size(), false, null, null);
    }

    public boolean describesStructure() {
        return STRUCTURE_RANGE.equals(range);
    }
}
