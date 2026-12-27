package com.formsai.service.sheet.operation;

import static com.formsai.util.Text.plural;
import static com.formsai.util.Text.quoted;

import com.formsai.model.sheet.SheetAction.Change;
import com.formsai.model.sheet.SheetAction.Step;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetOperation.Dimension;
import com.formsai.model.sheet.SheetOperation.InsertColumns;
import com.formsai.model.sheet.SheetOperation.RangeWrite;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.service.sheet.operation.RangeWording.Span;
import com.formsai.util.A1Notation;
import com.formsai.util.A1Notation.Bounds;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class OperationDescriber implements SheetOperation.Visitor<List<Step>> {

    private static final int MAX_LISTED_HEADERS = 8;

    private enum Verb {
        ADD("Add", "Added"), CLEAR("Clear", "Cleared"), CONNECT("Connect", "Connected"), CREATE("Create", "Created"),
        DELETE("Delete", "Deleted"), FORMAT("Format", "Formatted"), INSERT("Insert", "Inserted"),
        LOOK_UP("Look up", "Looked up"), READ("Read", "Read"), RENAME("Rename", "Renamed"), RESIZE("Resize", "Resized"),
        SET("Set", "Set"), UPDATE("Update", "Updated"), USE("Use", "Used"), WRITE("Write", "Wrote");

        private final String present;
        private final String past;

        Verb(String present, String past) {
            this.present = present;
            this.past = past;
        }
    }

    private final List<Tab> tabs;

    private OperationDescriber(List<Tab> tabs) {
        this.tabs = tabs;
    }

    public static List<Step> describe(List<SheetOperation> operations, List<Tab> tabs) {
        OperationDescriber describer = new OperationDescriber(tabs);
        List<Step> steps = new ArrayList<>();
        for (int index = 0; index < operations.size(); index++) {
            SheetOperation next = index + 1 < operations.size() ? operations.get(index + 1) : null;
            Step newColumn = describer.describeNewColumn(operations.get(index), next);
            if (newColumn == null) {
                steps.addAll(operations.get(index).accept(describer));
            } else {
                steps.add(newColumn);
                index++;
            }
        }
        return steps;
    }

    @Override
    public List<Step> visit(SheetOperation.CreateSpreadsheet operation) {
        List<Step> steps = new ArrayList<>(step(Verb.CREATE, "the spreadsheet " + quoted(operation.title())));
        for (SheetOperation.TabBlueprint tab : operation.tabs()) {
            String columns = tab.headers() == null ? "" : " with columns " + listed(tab.headers());
            String rows = tab.rows() == null ? "" : " and " + plural(tab.rows().size(), "row") + " of data";
            steps.addAll(step(Verb.ADD, "the tab " + quoted(tab.title()) + columns + rows));
        }
        return steps;
    }

    @Override
    public List<Step> visit(SheetOperation.LinkExistingSpreadsheet operation) {
        String title = operation.title() == null ? "" : " " + quoted(operation.title());
        return Stream.of(
                step(Verb.CONNECT, "the existing Google Sheet" + title + " to this chat"),
                step(Verb.USE, "it for the next Google Sheets requests in this chat")).flatMap(List::stream).toList();
    }

    @Override
    public List<Step> visit(SheetOperation.RenameSpreadsheet operation) {
        return step(Verb.RENAME, "the spreadsheet to " + quoted(operation.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.GetSpreadsheet operation) {
        return step(Verb.LOOK_UP, "the tabs and columns of the spreadsheet");
    }

    @Override
    public List<Step> visit(SheetOperation.ReadRange operation) {
        Tab tab = tab(operation.sheet());
        String target = " from " + quoted(tab.title())
                + (Boolean.TRUE.equals(operation.summarize()) ? " and summarize them" : "");
        if (Boolean.TRUE.equals(operation.explicitRange())) {
            return step(Verb.READ, operation.range() + target);
        }
        RangeWording range = RangeWording.of(operation.range(), tab);
        return step(Verb.READ, range.text() + target, range.note());
    }

    @Override
    public List<Step> visit(RangeWrite operation) {
        Tab tab = tab(operation.sheet());
        List<List<String>> values = operation.values();
        Bounds bounds = A1Notation.bounds(operation.range());
        int startRow = bounds.startRow() == null ? 1 : bounds.startRow() + 1;
        int startColumn = bounds.startColumn() == null ? 0 : bounds.startColumn();
        int height = values.size();
        int width = Math.max(1, values.stream().mapToInt(List::size).max().orElse(1));
        String onTab = " on " + quoted(tab.title());
        if (startRow == 1) {
            return describeHeaderWrite(values, width, startColumn, tab, onTab);
        }
        String column = RangeWording.header(tab, startColumn);
        if (height == 1 && width == 1) {
            return step(Verb.SET, (column == null ? "one cell" : quoted(column)) + " in row " + startRow + " to "
                    + quoted(firstCell(values)) + onTab);
        }
        String rows = rowList(startRow, height);
        if (width == 1) {
            return step(Verb.UPDATE, (column == null ? plural(height, "cell") : "the " + quoted(column) + " values")
                    + " in " + rows + onTab);
        }
        Span columns = new Span(startColumn, startColumn + width - 1);
        if (startColumn == 0 && RangeWording.coversAllColumns(tab, columns)) {
            String name = height == 1 ? recordName(values.get(0), tab) : "";
            return name.isEmpty()
                    ? step(Verb.WRITE, plural(height, "row") + " of data to " + quoted(tab.title()) + " (" + rows + ")")
                    : step(Verb.WRITE, name + "'s record to row " + startRow + " of " + quoted(tab.title()));
        }
        String names = RangeWording.columnNames(tab, columns, "column");
        return step(Verb.UPDATE, (names == null ? plural(height * width, "cell") : "the " + names) + " in " + rows + onTab);
    }

    @Override
    public List<Step> visit(SheetOperation.AppendRows operation) {
        Tab tab = tab(operation.sheet());
        String name = operation.values().size() == 1 ? recordName(operation.values().get(0), tab) : "";
        return step(Verb.ADD, (name.isEmpty() ? plural(operation.values().size(), "row") : name + "'s record")
                + " to " + quoted(tab.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.ClearRange operation) {
        Tab tab = tab(operation.sheet());
        RangeWording range = RangeWording.of(operation.range(), tab);
        return step(Verb.CLEAR, range.text() + " from " + quoted(tab.title()), range.note());
    }

    @Override
    public List<Step> visit(SheetOperation.AddTab operation) {
        return step(Verb.CREATE, "a new sheet tab called " + quoted(operation.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.RenameTab operation) {
        return step(Verb.RENAME, "the " + quoted(operation.sheet()) + " tab to " + quoted(operation.newTitle()));
    }

    @Override
    public List<Step> visit(SheetOperation.DeleteTab operation) {
        return step(Verb.DELETE, "the " + quoted(operation.sheet()) + " tab and everything in it");
    }

    @Override
    public List<Step> visit(SheetOperation.InsertRows operation) {
        String rows = plural(operation.count(), "empty row");
        String title = quoted(tab(operation.sheet()).title());
        return operation.beforeRow() == null
                ? step(Verb.ADD, rows + " to " + title)
                : step(Verb.INSERT, rows + " above row " + operation.beforeRow() + " in " + title);
    }

    @Override
    public List<Step> visit(InsertColumns operation) {
        Tab tab = tab(operation.sheet());
        int count = operation.count();
        if (operation.beforeColumn() == null) {
            return step(Verb.ADD, (count == 1 ? "an empty column" : plural(count, "empty column")) + " to " + quoted(tab.title()));
        }
        String before = RangeWording.header(tab, A1Notation.columnIndex(operation.beforeColumn()));
        return step(Verb.ADD, (count == 1 ? "a new column" : count + " new columns")
                + (before == null ? "" : " before " + quoted(before)) + " on " + quoted(tab.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.DeleteRows operation) {
        return step(Verb.DELETE, rowList(operation.startRow(), operation.count()) + " from "
                + quoted(tab(operation.sheet()).title()));
    }

    @Override
    public List<Step> visit(SheetOperation.DeleteColumns operation) {
        Tab tab = tab(operation.sheet());
        return step(Verb.DELETE, columnList(tab, operation.startColumn(), operation.count()) + " from " + quoted(tab.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.FormatCells operation) {
        Tab tab = tab(operation.sheet());
        RangeWording range = RangeWording.of(operation.range(), tab);
        return step(Verb.FORMAT, range.text() + " on " + quoted(tab.title()) + " (" + formatting(operation) + ")", range.note());
    }

    @Override
    public List<Step> visit(SheetOperation.Resize operation) {
        Tab tab = tab(operation.sheet());
        String target = operation.dimension() == Dimension.COLUMNS
                ? columnList(tab, operation.start(), operation.count())
                : rowList(Character.isDigit(operation.start().charAt(0)) ? Integer.parseInt(operation.start()) : 1,
                        operation.count());
        return step(Verb.RESIZE, target + " on " + quoted(tab.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.SetHeaderRow operation) {
        return step(Verb.SET, "the header row on " + quoted(tab(operation.sheet()).title()) + " to " + listed(operation.headers()));
    }

    @Override
    public List<Step> visit(SheetOperation.SetFormula operation) {
        Tab tab = tab(operation.sheet());
        Bounds bounds = A1Notation.bounds(operation.cell());
        String column = RangeWording.header(tab, bounds.startColumn());
        return step(Verb.ADD, "the formula " + operation.formula() + " to " + (column == null ? "a cell" : quoted(column))
                + " in row " + (bounds.startRow() + 1) + " on " + quoted(tab.title()));
    }

    @Override
    public List<Step> visit(SheetOperation.UpdateRecord operation) {
        SheetOperation.RecordTarget target = operation.target();
        if (target == null) {
            String columns = operation.changes().stream().map(SheetOperation.FieldChange::column).collect(Collectors.joining(" and "));
            return step(Verb.UPDATE, operation.match().value() + "'s " + columns);
        }
        return target.changes().stream().map(change -> new Step(
                "Update " + target.label() + "'s " + change.column(),
                "Updated " + target.label() + "'s " + change.column() + " from "
                        + quoted(change.from().isEmpty() ? "empty" : change.from()) + " to " + quoted(change.to()),
                new Change(change.from(), change.to()), null)).toList();
    }

    private Step describeNewColumn(SheetOperation operation, SheetOperation next) {
        if (!(operation instanceof InsertColumns insert) || insert.count() != 1 || insert.beforeColumn() == null
                || !(next instanceof RangeWrite write) || !java.util.Objects.equals(write.sheet(), insert.sheet())) {
            return null;
        }
        Bounds bounds = A1Notation.bounds(write.range());
        int column = A1Notation.columnIndex(insert.beforeColumn());
        boolean writesHeader = Integer.valueOf(0).equals(bounds.startRow()) && Integer.valueOf(column).equals(bounds.startColumn())
                && write.values().size() == 1 && write.values().get(0).size() == 1 && !firstCell(write.values()).isEmpty();
        if (!writesHeader) {
            return null;
        }
        Tab tab = tab(insert.sheet());
        String after = column > 0 ? RangeWording.header(tab, column - 1) : null;
        String before = RangeWording.header(tab, column);
        String position = after != null ? " after " + quoted(after) : before != null ? " before " + quoted(before) : "";
        return step(Verb.ADD, "a " + quoted(firstCell(write.values())) + " column" + position + " on " + quoted(tab.title())).get(0);
    }

    private List<Step> describeHeaderWrite(List<List<String>> values, int width, int startColumn, Tab tab, String onTab) {
        if (values.size() > 1) {
            return step(Verb.WRITE, plural(values.size() - 1, "data row") + " to " + quoted(tab.title()), RangeWording.HEADER_NOTE);
        }
        if (width > 1) {
            return step(Verb.UPDATE, "the header row" + onTab);
        }
        String current = RangeWording.header(tab, startColumn);
        String next = firstCell(values);
        if (current == null) {
            return step(Verb.ADD, "a " + quoted(next) + " column" + onTab);
        }
        Step renamed = step(Verb.RENAME, "the " + quoted(current) + " column to " + quoted(next) + onTab).get(0);
        return List.of(new Step(renamed.text(), renamed.done(), new Change(current, next), null));
    }

    private Tab tab(String title) {
        Tab tab = Tab.findOrFirst(tabs, title);
        return tab != null ? tab : new Tab(0, title == null ? "the first tab" : title, 0, 0, List.of());
    }

    private static List<Step> step(Verb verb, String object) {
        return step(verb, object, null);
    }

    private static List<Step> step(Verb verb, String object, String note) {
        return List.of(new Step(verb.present + " " + object, verb.past + " " + object, null, note));
    }

    private static String firstCell(List<List<String>> values) {
        return values.get(0).isEmpty() ? "" : values.get(0).get(0);
    }

    private static String rowList(int first, int count) {
        return count == 1 ? "row " + first : "rows " + first + " to " + (first + count - 1);
    }

    private static String columnList(Tab tab, String startColumn, int count) {
        int start = A1Notation.isColumn(startColumn) ? A1Notation.columnIndex(startColumn) : -1;
        String names = RangeWording.columnNames(tab, new Span(start, start + count - 1), "column");
        return names == null ? plural(count, "column") : "the " + names;
    }

    private static String recordName(List<String> row, Tab tab) {
        for (int index = 0; index < tab.headers().size(); index++) {
            if (Text.found(RangeWording.NAME_HEADER, tab.headers().get(index))) {
                return index < row.size() ? Text.trim(row.get(index)) : "";
            }
        }
        return "";
    }

    private static String formatting(SheetOperation.FormatCells operation) {
        List<String> parts = new ArrayList<>();
        if (operation.bold() != null) {
            parts.add(operation.bold() ? "bold" : "not bold");
        }
        if (operation.italic() != null) {
            parts.add(operation.italic() ? "italic" : "not italic");
        }
        if (operation.backgroundColor() != null) {
            parts.add("background color");
        }
        if (operation.textColor() != null) {
            parts.add("text color");
        }
        if (operation.horizontalAlignment() != null) {
            parts.add(Text.lower(operation.horizontalAlignment().name()) + " aligned");
        }
        return String.join(", ", parts);
    }

    private static String listed(List<String> values) {
        String shown = values.stream().limit(MAX_LISTED_HEADERS).collect(Collectors.joining(", "));
        int hidden = values.size() - MAX_LISTED_HEADERS;
        return hidden > 0 ? shown + " and " + hidden + " more" : shown;
    }
}
