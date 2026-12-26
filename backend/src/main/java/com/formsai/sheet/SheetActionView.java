package com.formsai.sheet;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SheetActionView(UUID id, SheetAction.Kind kind, SheetAction.Status status, String spreadsheetTitle,
                              String summary, List<SheetAction.Step> steps, boolean destructive, String spreadsheetUrl,
                              Spreadsheet.Origin spreadsheetOrigin, List<String> tabs, String error, TableView table,
                              Instant updatedAt) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record TableView(String range, List<List<String>> values, int totalRows, boolean truncated,
                            Boolean explicitRange, SheetTable.RecordRow record, String label) {

        static TableView of(SheetTable table) {
            return table == null ? null : new TableView(table.range(), table.values(), table.totalRows(),
                    table.truncated(), table.explicitRange(), table.record(), new TableWording(table).label());
        }
    }
}
