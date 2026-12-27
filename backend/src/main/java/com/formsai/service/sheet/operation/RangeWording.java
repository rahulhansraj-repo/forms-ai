package com.formsai.service.sheet.operation;

import static com.formsai.util.Text.plural;
import static com.formsai.util.Text.quoted;

import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.util.A1Notation;
import com.formsai.util.A1Notation.Bounds;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

record RangeWording(String text, String note) {

    static final String HEADER_NOTE = "Header row included";
    static final Pattern NAME_HEADER = Text.pattern("\\bname\\b");

    record Span(int first, Integer last) {

        private boolean isOpenFrom(int start) {
            return first == start && last == null;
        }

        private boolean isSingle() {
            return last != null && last == first;
        }
    }

    static RangeWording of(String range, Tab tab) {
        Bounds bounds = A1Notation.bounds(range);
        Span rows = bounds.startRow() == null ? null : new Span(bounds.startRow() + 1, bounds.endRow());
        Span columns = bounds.startColumn() == null || bounds.endColumn() == null
                ? null : new Span(bounds.startColumn(), bounds.endColumn() - 1);
        boolean hasHeader = hasHeaders(tab);
        boolean includesHeader = hasHeader && (rows == null || rows.first() == 1);
        if (columns != null && columns.isSingle()) {
            boolean counted = rows != null && rows.first() == 1 && rows.last() != null && rows.last() > 1;
            return new RangeWording(singleColumn(rows, header(tab, columns.first()), hasHeader),
                    includesHeader && counted ? HEADER_NOTE : null);
        }
        boolean someColumns = columns != null && !coversAllColumns(tab, columns);
        if (rows != null && rows.first() == 1 && rows.isSingle()) {
            String headers = someColumns ? columnNames(tab, columns, "header") : null;
            return new RangeWording(headers == null ? "the header row" : "the " + headers, null);
        }
        String names = someColumns ? columnNames(tab, columns, "column") : null;
        String text = rowsText(rows, hasHeader);
        return new RangeWording(names == null ? text : text + " of the " + names, includesHeader ? HEADER_NOTE : null);
    }

    static String columnNames(Tab tab, Span columns, String noun) {
        List<String> names = new ArrayList<>();
        for (int index = columns.first(); index <= columns.last(); index++) {
            String header = header(tab, index);
            if (header == null) {
                return null;
            }
            names.add(quoted(header));
        }
        return switch (names.size()) {
            case 0 -> null;
            case 1 -> names.get(0) + " " + noun;
            case 2 -> names.get(0) + " and " + names.get(1) + " " + noun + "s";
            default -> names.get(0) + " to " + names.get(names.size() - 1) + " " + noun + "s";
        };
    }

    static boolean coversAllColumns(Tab tab, Span columns) {
        return !hasHeaders(tab) || columns.first() == 0 && columns.last() >= tab.headers().size() - 1;
    }

    static String header(Tab tab, int index) {
        String header = index >= 0 && index < tab.headers().size() ? Text.trim(tab.headers().get(index)) : "";
        return header.isEmpty() ? null : header;
    }

    private static boolean hasHeaders(Tab tab) {
        return tab.headers().stream().anyMatch(header -> !Text.trim(header).isEmpty());
    }

    private static String singleColumn(Span rows, String name, boolean hasHeader) {
        String values = name == null ? "the values in one column" : "the " + quoted(name) + " values";
        if (rows == null || rows.isOpenFrom(1)) {
            return name == null ? "a whole column" : "the whole " + quoted(name) + " column";
        }
        if (rows.isSingle()) {
            if (name == null) {
                return "one cell in row " + rows.first();
            }
            return rows.first() == 1 ? "the " + quoted(name) + " header" : "the " + quoted(name) + " value in row " + rows.first();
        }
        if (rows.last() == null) {
            return rows.first() == 2 ? values : values + " from row " + rows.first() + " onward";
        }
        if (rows.first() == 1 && hasHeader) {
            int count = rows.last() - 1;
            if (name == null) {
                return "the first " + plural(count, "value") + " in one column";
            }
            return "the first " + (count == 1 ? "" : count + " ") + quoted(name) + " value" + (count == 1 ? "" : "s");
        }
        return values + " in rows " + rows.first() + " to " + rows.last();
    }

    private static String rowsText(Span rows, boolean hasHeader) {
        if (rows == null || rows.isOpenFrom(1)) {
            return hasHeader ? "every data row" : "every row";
        }
        if (rows.last() == null) {
            return rows.first() == 2 ? "every row below the header" : "every row from row " + rows.first() + " onward";
        }
        if (rows.first() == 1) {
            int dataRows = rows.last() - 1;
            if (!hasHeader) {
                return "the first " + plural(rows.last(), "row");
            }
            return dataRows == 1 ? "the first data row" : "the first " + dataRows + " data rows";
        }
        return rows.isSingle() ? "row " + rows.first() : "rows " + rows.first() + " to " + rows.last();
    }
}
