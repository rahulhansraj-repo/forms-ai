package com.formsai.model.sheet;

import com.formsai.util.Text;
import java.util.List;

public record SheetGrid(List<String> headers, List<List<String>> rows) {

    public static final int FIRST_DATA_ROW = 2;

    public List<String> recordAt(int row) {
        int index = row - FIRST_DATA_ROW;
        if (index < 0 || index >= rows.size()) {
            return null;
        }
        List<String> cells = rows.get(index);
        return cells.stream().allMatch(cell -> Text.trim(cell).isEmpty()) ? null : cells;
    }

    public static String cell(List<String> cells, int column) {
        return column < cells.size() ? Text.trim(cells.get(column)) : "";
    }
}
