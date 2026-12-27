package com.formsai.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetTable;
import com.formsai.model.sheet.Spreadsheet;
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
    }
}
