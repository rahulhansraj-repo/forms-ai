package com.formsai.service.sheet;

import static com.formsai.util.Text.plural;
import static com.formsai.util.Text.quoted;

import com.formsai.model.sheet.SheetTable;
import com.formsai.util.A1Notation;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TableWording {

    private static final Pattern QUALIFIED_RANGE = Pattern.compile("'((?:[^']|'')*)'!(.+)");
    private static final String HEADER_NOTE = "header row included";

    private final SheetTable table;
    private final String tabTitle;
    private final String range;
    private final boolean startsWithHeader;

    TableWording(SheetTable table) {
        this.table = table;
        Matcher qualified = QUALIFIED_RANGE.matcher(table.range());
        boolean matches = qualified.matches();
        this.tabTitle = matches ? qualified.group(1).replace("''", "'") : "Sheet";
        this.range = matches ? qualified.group(2) : table.range();
        this.startsWithHeader = !table.values().isEmpty()
                && Integer.valueOf(0).equals(A1Notation.bounds(range).startRow());
    }

    String label() {
        if (table.describesStructure()) {
            return "All tabs";
        }
        String detail;
        if (table.record() != null) {
            detail = "row " + table.record().row();
        } else if (table.explicitRange() != null) {
            detail = range;
        } else if (showsOnlyHeader()) {
            detail = "header row only";
        } else {
            detail = rowCount() + (startsWithHeader ? " · " + HEADER_NOTE : "");
        }
        return tabTitle + " · " + detail;
    }

    String summary() {
        if (table.describesStructure()) {
            return "every tab with its size and header row";
        }
        String source = " from " + quoted(tabTitle);
        if (table.record() != null) {
            return "row " + table.record().row() + source;
        }
        if (table.explicitRange() != null) {
            return range + source;
        }
        if (showsOnlyHeader()) {
            return "only the header row" + source;
        }
        return (table.truncated() ? "the " : "") + rowCount() + source + (startsWithHeader ? " (" + HEADER_NOTE + ")" : "");
    }

    private boolean showsOnlyHeader() {
        return startsWithHeader && table.values().size() == 1;
    }

    private String rowCount() {
        String noun = startsWithHeader ? "data row" : "row";
        int headerRows = startsWithHeader ? 1 : 0;
        int shown = table.values().size() - headerRows;
        return table.truncated()
                ? "first " + shown + " of " + (table.totalRows() - headerRows) + " " + noun + "s"
                : plural(shown, noun);
    }
}
