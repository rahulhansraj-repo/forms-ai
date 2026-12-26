package com.formsai.sheet.operation;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @Type(value = SheetOperation.CreateSpreadsheet.class, name = "CREATE_SPREADSHEET"),
        @Type(value = SheetOperation.LinkExistingSpreadsheet.class, name = "LINK_EXISTING_SPREADSHEET"),
        @Type(value = SheetOperation.RenameSpreadsheet.class, name = "UPDATE_SPREADSHEET_TITLE"),
        @Type(value = SheetOperation.GetSpreadsheet.class, name = "GET_SPREADSHEET"),
        @Type(value = SheetOperation.ReadRange.class, name = "READ_RANGE"),
        @Type(value = SheetOperation.WriteRange.class, name = "WRITE_RANGE"),
        @Type(value = SheetOperation.UpdateRange.class, name = "UPDATE_RANGE"),
        @Type(value = SheetOperation.AppendRows.class, name = "APPEND_ROWS"),
        @Type(value = SheetOperation.ClearRange.class, name = "CLEAR_RANGE"),
        @Type(value = SheetOperation.AddTab.class, name = "ADD_SHEET"),
        @Type(value = SheetOperation.RenameTab.class, name = "RENAME_SHEET"),
        @Type(value = SheetOperation.DeleteTab.class, name = "DELETE_SHEET_TAB"),
        @Type(value = SheetOperation.InsertRows.class, name = "INSERT_ROWS"),
        @Type(value = SheetOperation.InsertColumns.class, name = "INSERT_COLUMNS"),
        @Type(value = SheetOperation.DeleteRows.class, name = "DELETE_ROWS"),
        @Type(value = SheetOperation.DeleteColumns.class, name = "DELETE_COLUMNS"),
        @Type(value = SheetOperation.FormatCells.class, name = "UPDATE_CELL_FORMAT"),
        @Type(value = SheetOperation.Resize.class, name = "UPDATE_DIMENSION_SIZE"),
        @Type(value = SheetOperation.SetHeaderRow.class, name = "SET_HEADER_ROW"),
        @Type(value = SheetOperation.SetFormula.class, name = "SET_FORMULA"),
        @Type(value = SheetOperation.UpdateRecord.class, name = "UPDATE_RECORD")
})
public sealed interface SheetOperation {

    <R> R accept(Visitor<R> visitor);

    default boolean removesData() {
        return false;
    }

    enum Dimension { ROWS, COLUMNS }

    enum Alignment { LEFT, CENTER, RIGHT }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record TabBlueprint(String title, List<String> headers, List<List<String>> rows) {
    }

    record CreateSpreadsheet(String title, List<TabBlueprint> tabs) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record LinkExistingSpreadsheet(String spreadsheetId, String title, List<String> tabs) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record RenameSpreadsheet(String title) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record GetSpreadsheet() implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record ReadRange(String sheet, String range, Boolean summarize, Boolean explicitRange) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }

        public ReadRange markExplicit() {
            return new ReadRange(sheet, range, summarize, true);
        }
    }

    sealed interface RangeWrite extends SheetOperation {

        String sheet();

        String range();

        List<List<String>> values();

        @Override
        default <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record WriteRange(String sheet, String range, List<List<String>> values) implements RangeWrite {
    }

    record UpdateRange(String sheet, String range, List<List<String>> values) implements RangeWrite {
    }

    record AppendRows(String sheet, List<List<String>> values) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record ClearRange(String sheet, String range) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }

        @Override
        public boolean removesData() {
            return true;
        }
    }

    record AddTab(String title) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record RenameTab(String sheet, String newTitle) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record DeleteTab(String sheet) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }

        @Override
        public boolean removesData() {
            return true;
        }
    }

    record InsertRows(String sheet, Integer beforeRow, int count) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record InsertColumns(String sheet, String beforeColumn, int count) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record DeleteRows(String sheet, int startRow, int count) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }

        @Override
        public boolean removesData() {
            return true;
        }
    }

    record DeleteColumns(String sheet, String startColumn, int count) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }

        @Override
        public boolean removesData() {
            return true;
        }
    }

    record FormatCells(String sheet, String range, Boolean bold, Boolean italic, String backgroundColor, String textColor,
                       Alignment horizontalAlignment) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record Resize(String sheet, Dimension dimension, String start, int count, int pixelSize) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record SetHeaderRow(String sheet, List<String> headers) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record SetFormula(String sheet, String cell, String formula) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    record UpdateRecord(String sheet, RecordMatch match, List<FieldChange> changes, RecordTarget target) implements SheetOperation {
        @Override
        public <R> R accept(Visitor<R> visitor) {
            return visitor.visit(this);
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RecordMatch(String column, String value) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record FieldChange(String column, String value, String from) {
    }

    record RecordTarget(int row, String label, List<ResolvedChange> changes) {
    }

    record ResolvedChange(String column, String from, String to) {
    }

    interface Visitor<R> {

        R visit(CreateSpreadsheet operation);

        R visit(LinkExistingSpreadsheet operation);

        R visit(RenameSpreadsheet operation);

        R visit(GetSpreadsheet operation);

        R visit(ReadRange operation);

        R visit(RangeWrite operation);

        R visit(AppendRows operation);

        R visit(ClearRange operation);

        R visit(AddTab operation);

        R visit(RenameTab operation);

        R visit(DeleteTab operation);

        R visit(InsertRows operation);

        R visit(InsertColumns operation);

        R visit(DeleteRows operation);

        R visit(DeleteColumns operation);

        R visit(FormatCells operation);

        R visit(Resize operation);

        R visit(SetHeaderRow operation);

        R visit(SetFormula operation);

        R visit(UpdateRecord operation);
    }
}
