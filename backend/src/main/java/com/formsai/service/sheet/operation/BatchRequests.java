package com.formsai.service.sheet.operation;

import com.formsai.model.sheet.SheetOperation.Dimension;
import com.formsai.model.sheet.SheetOperation.FormatCells;
import com.formsai.util.A1Notation;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class BatchRequests {

    private BatchRequests() {
    }

    static Map<String, Object> addTab(String title) {
        return Map.of("addSheet", Map.of("properties", Map.of("title", title)));
    }

    static Map<String, Object> renameTab(int sheetId, String title) {
        return Map.of("updateSheetProperties",
                Map.of("properties", Map.of("sheetId", sheetId, "title", title), "fields", "title"));
    }

    static Map<String, Object> deleteTab(int sheetId) {
        return Map.of("deleteSheet", Map.of("sheetId", sheetId));
    }

    static Map<String, Object> insert(int sheetId, Dimension dimension, int startIndex, int count) {
        return Map.of("insertDimension",
                Map.of("range", span(sheetId, dimension, startIndex, count), "inheritFromBefore", startIndex > 0));
    }

    static Map<String, Object> append(int sheetId, Dimension dimension, int count) {
        return Map.of("appendDimension", Map.of("sheetId", sheetId, "dimension", dimension, "length", count));
    }

    static Map<String, Object> delete(int sheetId, Dimension dimension, int startIndex, int count) {
        return Map.of("deleteDimension", Map.of("range", span(sheetId, dimension, startIndex, count)));
    }

    static Map<String, Object> resize(int sheetId, Dimension dimension, int startIndex, int count, int pixelSize) {
        return Map.of("updateDimensionProperties", Map.of(
                "range", span(sheetId, dimension, startIndex, count),
                "properties", Map.of("pixelSize", pixelSize),
                "fields", "pixelSize"));
    }

    static Map<String, Object> freezeHeaderRow(int sheetId) {
        return Map.of("updateSheetProperties", Map.of(
                "properties", Map.of("sheetId", sheetId, "gridProperties", Map.of("frozenRowCount", 1)),
                "fields", "gridProperties.frozenRowCount"));
    }

    static Map<String, Object> renameSpreadsheet(String title) {
        return Map.of("updateSpreadsheetProperties", Map.of("properties", Map.of("title", title), "fields", "title"));
    }

    static Map<String, Object> format(int sheetId, FormatCells operation) {
        Map<String, Object> textFormat = new LinkedHashMap<>();
        Map<String, Object> cellFormat = new LinkedHashMap<>();
        List<String> fields = new ArrayList<>();
        if (operation.bold() != null) {
            textFormat.put("bold", operation.bold());
            fields.add("textFormat.bold");
        }
        if (operation.italic() != null) {
            textFormat.put("italic", operation.italic());
            fields.add("textFormat.italic");
        }
        if (operation.textColor() != null) {
            textFormat.put("foregroundColor", color(operation.textColor()));
            fields.add("textFormat.foregroundColor");
        }
        if (operation.backgroundColor() != null) {
            cellFormat.put("backgroundColor", color(operation.backgroundColor()));
            fields.add("backgroundColor");
        }
        if (operation.horizontalAlignment() != null) {
            cellFormat.put("horizontalAlignment", operation.horizontalAlignment());
            fields.add("horizontalAlignment");
        }
        if (!textFormat.isEmpty()) {
            cellFormat.put("textFormat", textFormat);
        }
        return Map.of("repeatCell", Map.of(
                "range", gridRange(sheetId, A1Notation.bounds(operation.range())),
                "cell", Map.of("userEnteredFormat", cellFormat),
                "fields", "userEnteredFormat(" + String.join(",", fields) + ")"));
    }

    private static Map<String, Object> span(int sheetId, Dimension dimension, int startIndex, int count) {
        return Map.of("sheetId", sheetId, "dimension", dimension, "startIndex", startIndex, "endIndex", startIndex + count);
    }

    private static Map<String, Object> gridRange(int sheetId, A1Notation.Bounds bounds) {
        Map<String, Object> range = new LinkedHashMap<>();
        range.put("sheetId", sheetId);
        putIfPresent(range, "startRowIndex", bounds.startRow());
        putIfPresent(range, "endRowIndex", bounds.endRow());
        putIfPresent(range, "startColumnIndex", bounds.startColumn());
        putIfPresent(range, "endColumnIndex", bounds.endColumn());
        return range;
    }

    private static void putIfPresent(Map<String, Object> target, String key, Integer value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private static Map<String, Object> color(String hex) {
        return Map.of("red", channel(hex, 1), "green", channel(hex, 3), "blue", channel(hex, 5));
    }

    private static double channel(String hex, int offset) {
        return Integer.parseInt(hex.substring(offset, offset + 2), 16) / 255.0;
    }
}
