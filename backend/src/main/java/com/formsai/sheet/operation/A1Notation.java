package com.formsai.sheet.operation;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class A1Notation {

    private static final String CELL = "[A-Z]{1,3}[1-9]\\d{0,6}";
    private static final String COLUMN = "[A-Z]{1,3}";
    private static final String ENDPOINT = "(?:" + CELL + "|" + COLUMN + "|[1-9]\\d{0,6})";
    private static final Pattern RANGE = Pattern.compile(ENDPOINT + "(?::" + ENDPOINT + ")?");
    private static final Pattern SINGLE_CELL = Pattern.compile(CELL);
    private static final Pattern SINGLE_COLUMN = Pattern.compile(COLUMN);
    private static final Pattern ENDPOINT_PARTS = Pattern.compile("([A-Z]{0,3})(\\d*)");

    public record Bounds(Integer startRow, Integer endRow, Integer startColumn, Integer endColumn) {
    }

    private record Endpoint(Integer column, Integer row) {
    }

    private A1Notation() {
    }

    public static boolean isRange(String value) {
        return RANGE.matcher(value).matches();
    }

    public static boolean isCell(String value) {
        return SINGLE_CELL.matcher(value).matches();
    }

    public static boolean isColumn(String value) {
        return SINGLE_COLUMN.matcher(value).matches();
    }

    public static int columnIndex(String letters) {
        int total = 0;
        for (char letter : letters.toCharArray()) {
            total = total * 26 + (letter - 'A' + 1);
        }
        return total - 1;
    }

    public static String columnLetters(int index) {
        StringBuilder letters = new StringBuilder();
        for (int remaining = index + 1; remaining > 0; remaining = (remaining - 1) / 26) {
            letters.insert(0, (char) ('A' + (remaining - 1) % 26));
        }
        return letters.toString();
    }

    public static String qualify(String tabTitle, String range) {
        return "'" + tabTitle.replace("'", "''") + "'!" + range;
    }

    public static Bounds bounds(String range) {
        String[] ends = range.split(":", -1);
        Endpoint start = endpoint(ends[0]);
        Endpoint end = ends.length > 1 ? endpoint(ends[1]) : start;
        return new Bounds(
                start.row() == null ? null : start.row() - 1,
                end.row(),
                start.column(),
                end.column() == null ? null : end.column() + 1);
    }

    private static Endpoint endpoint(String text) {
        Matcher parts = ENDPOINT_PARTS.matcher(text);
        if (!parts.matches()) {
            return new Endpoint(null, null);
        }
        return new Endpoint(
                parts.group(1).isEmpty() ? null : columnIndex(parts.group(1)),
                parts.group(2).isEmpty() ? null : Integer.valueOf(parts.group(2)));
    }
}
