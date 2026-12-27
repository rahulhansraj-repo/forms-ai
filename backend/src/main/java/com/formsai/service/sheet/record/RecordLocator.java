package com.formsai.service.sheet.record;

import static com.formsai.model.sheet.SheetGrid.cell;

import com.formsai.model.sheet.SheetGrid;
import com.formsai.service.sheet.record.HeaderMatcher.Kind;
import com.formsai.util.Words;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

final class RecordLocator {

    record Lookup(String column, String value, Integer row) {

        static Lookup byRow(int row) {
            return new Lookup(null, null, row);
        }

        static Lookup byValue(String column, String value) {
            return new Lookup(column, value, null);
        }
    }

    sealed interface Location {
    }

    record Found(int row, Integer column, List<String> cells, boolean exact) implements Location {

        String matchedValue() {
            return column == null ? "" : cell(cells, column);
        }
    }

    record Ambiguous(int count, int column) implements Location {
    }

    record NotFound(Integer column) implements Location {
    }

    record UnknownColumn(String column) implements Location {
    }

    private static final Pattern LETTER = Pattern.compile("\\p{L}");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    private RecordLocator() {
    }

    static Location locate(SheetGrid grid, Lookup lookup) {
        if (lookup.row() != null) {
            List<String> cells = grid.recordAt(lookup.row());
            return cells == null ? new NotFound(null) : new Found(lookup.row(), null, cells, true);
        }
        String value = Words.comparable(Words.withoutPossessive(lookup.value()));
        if (value.isEmpty()) {
            return new NotFound(null);
        }
        Integer requested = lookup.column() == null ? null : HeaderMatcher.find(grid.headers(), lookup.column());
        if (lookup.column() != null && requested == null) {
            return new UnknownColumn(lookup.column());
        }
        List<Integer> columns = requested == null ? rankedColumns(grid.headers(), value) : List.of(requested);
        for (int column : columns) {
            List<Integer> rows = matchingRows(grid, column, candidate -> Words.comparable(candidate).equals(value));
            if (!rows.isEmpty()) {
                return outcome(grid, rows, column, true);
            }
        }
        List<String> valueWords = Words.of(value);
        for (int column : columns) {
            if (isNameColumn(grid.headers(), column)) {
                List<Integer> rows = matchingRows(grid, column, candidate -> isPartOf(valueWords, Words.of(candidate)));
                if (!rows.isEmpty()) {
                    return outcome(grid, rows, column, false);
                }
            }
        }
        return new NotFound(requested != null ? requested : firstOfKind(grid.headers(), Kind.NAME));
    }

    static Integer firstOfKind(List<String> headers, Kind kind) {
        return first(headers, index -> HeaderMatcher.kindOf(headers.get(index)) == kind);
    }

    static boolean isNameColumn(List<String> headers, Integer column) {
        return column != null && column < headers.size() && HeaderMatcher.kindOf(headers.get(column)) == Kind.NAME;
    }

    static String label(SheetGrid grid, List<String> cells, String fallback) {
        Integer name = firstOfKind(grid.headers(), Kind.NAME);
        String value = name == null ? "" : cell(cells, name);
        return value.isEmpty() ? Words.withoutPossessive(fallback) : value;
    }

    static Integer keyColumn(SheetGrid grid, List<String> cells) {
        for (Kind kind : List.of(Kind.IDENTIFIER, Kind.EMAIL, Kind.NAME, Kind.OTHER)) {
            Integer column = first(grid.headers(), index ->
                    HeaderMatcher.kindOf(grid.headers().get(index)) == kind && !cell(cells, index).isEmpty());
            if (column != null) {
                return column;
            }
        }
        return null;
    }

    static Integer identityColumn(SheetGrid grid, List<String> cells, Integer except) {
        for (Kind kind : List.of(Kind.IDENTIFIER, Kind.EMAIL)) {
            Integer column = first(grid.headers(), index -> !Integer.valueOf(index).equals(except)
                    && HeaderMatcher.kindOf(grid.headers().get(index)) == kind && !cell(cells, index).isEmpty());
            if (column != null) {
                return column;
            }
        }
        return null;
    }

    static String identifierHeader(List<String> headers, Integer except) {
        Integer column = first(headers, index -> !Integer.valueOf(index).equals(except)
                && HeaderMatcher.kindOf(headers.get(index)) == Kind.IDENTIFIER);
        return column == null ? null : headers.get(column);
    }

    private static List<Integer> rankedColumns(List<String> headers, String value) {
        List<Kind> order;
        if (value.contains("@")) {
            order = List.of(Kind.EMAIL, Kind.IDENTIFIER, Kind.NAME, Kind.OTHER);
        } else if (DIGIT.matcher(value).find() && LETTER.matcher(value).find()) {
            order = List.of(Kind.IDENTIFIER, Kind.EMAIL, Kind.NAME, Kind.OTHER);
        } else {
            order = List.of(Kind.NAME, Kind.IDENTIFIER, Kind.EMAIL, Kind.OTHER);
        }
        return IntStream.range(0, headers.size()).boxed()
                .sorted(Comparator.comparingInt(index -> order.indexOf(HeaderMatcher.kindOf(headers.get(index))))).toList();
    }

    private static List<Integer> matchingRows(SheetGrid grid, int column, Predicate<String> matches) {
        return IntStream.range(0, grid.rows().size())
                .filter(index -> {
                    String value = cell(grid.rows().get(index), column);
                    return !value.isEmpty() && matches.test(value);
                })
                .mapToObj(index -> index + SheetGrid.FIRST_DATA_ROW).toList();
    }

    private static boolean isPartOf(List<String> valueWords, List<String> cellWords) {
        return valueWords.size() < cellWords.size() && Words.containsSequence(cellWords, valueWords);
    }

    private static Location outcome(SheetGrid grid, List<Integer> rows, int column, boolean exact) {
        if (rows.size() > 1) {
            return new Ambiguous(rows.size(), column);
        }
        int row = rows.get(0);
        return new Found(row, column, grid.rows().get(row - SheetGrid.FIRST_DATA_ROW), exact);
    }

    private static Integer first(List<String> headers, IntPredicate matches) {
        var found = IntStream.range(0, headers.size()).filter(matches).findFirst();
        return found.isPresent() ? found.getAsInt() : null;
    }
}
