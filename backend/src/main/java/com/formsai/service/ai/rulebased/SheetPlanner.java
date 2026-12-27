package com.formsai.service.ai.rulebased;

import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetTable;
import com.formsai.service.ai.AiContext.SpreadsheetSummary;
import com.formsai.service.ai.AiContext.TabSummary;
import com.formsai.util.A1Notation;
import com.formsai.util.Text;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class SheetPlanner {

    private static final String DEFAULT_TAB = "Sheet1";
    private static final String DEFAULT_TITLE = "Untitled spreadsheet";
    private static final int DEFAULT_READ_ROWS = 20;
    private static final int MAX_READ_COLUMNS = 26;

    private static final Pattern QUOTES = Text.pattern("^[\"“'‘]+|[\"”'’.]+$");
    private static final Pattern LIST_SEPARATOR = Text.pattern("\\s*(?:,|\\band\\b)\\s*");

    private static final Pattern COLUMN_LIST = Text.pattern("\\bcolumns?\\b\\s*(?:for|:|called|named|of|-)?\\s*(.+)$");
    private static final Pattern FROM_COLUMNS = Text.pattern("\\bcolumns?\\b.*$");
    private static final Pattern TAB_NAME = Text.pattern("\\btab\\s+(?:called|named)\\s+(.+?)(?:\\s+(?:with|and)\\b|[,.]|$)");
    private static final Pattern FROM_TAB_NAME = Text.pattern("\\b(?:with\\s+)?(?:a\\s+)?tab\\s+(?:called|named)\\b.*$");
    private static final Pattern NAME = Text.pattern("\\b(?:called|named|titled)\\s+(.+?)(?:\\s+with\\b|[,.]|$)");
    private static final Pattern PURPOSE = Text.pattern("\\bfor\\s+(?:my|our|a|an|the)?\\s*(.+?)(?:[,.]|$)");
    private static final Pattern TITLE_SUFFIX = Text.pattern("\\s+(?:with|that has|having)\\b.*$");

    private static final Pattern RENAME_SPREADSHEET = Text.pattern("\\b(?:rename|change)\\s+(?:the\\s+)?(?:title\\s+of\\s+the\\s+)?"
            + "spreadsheet(?:'s)?(?:\\s+title)?\\s+to\\s+(.+)$");
    private static final Pattern RENAME_TAB = Text.pattern("\\brename\\s+(?:the\\s+)?(?:sheet|tab)\\s+(.+?)\\s+to\\s+(.+)$");
    private static final Pattern RENAME_TAB_REVERSED = Text.pattern("\\brename\\s+(.+?)\\s+(?:tab|sheet)\\s+to\\s+(.+)$");
    private static final Pattern RENAME_SOMETHING = Text.pattern("\\brename\\s+(?:the\\s+)?(.+?)\\s+to\\s+(.+)$");
    private static final Pattern RENAME_ONLY_TAB = Text.pattern("\\brename\\s+(?:the\\s+)?(?:sheet|tab)\\s+to\\s+(.+)$");
    private static final Pattern ADD_TAB =
            Text.pattern("\\b(?:add|create)\\s+(?:a\\s+)?(?:new\\s+|another\\s+)?(?:sheet|tab)\\s+(?:called|named)\\s+(.+)$");
    private static final Pattern DELETE_TAB = Text.pattern("\\b(?:delete|remove)\\s+(?:the\\s+)?(?:sheet|tab)\\s+(.+)$");
    private static final Pattern ADD_ROWS = Text.pattern("\\badd\\s+(\\d{1,4})\\s+(?:more\\s+|empty\\s+|new\\s+|blank\\s+)?rows?\\b");
    private static final String AFTER_COLUMN = "(?:\\s+after\\s+(?:the\\s+)?(.+?)(?:\\s+column)?)?\\.?$";
    private static final Pattern ADD_COLUMN_CALLED =
            Text.pattern("\\badd\\s+(?:a\\s+)?(?:new\\s+)?column\\s+(?:called|named)\\s+(.+?)" + AFTER_COLUMN);
    private static final Pattern ADD_NAMED_COLUMN = Text.pattern("\\badd\\s+(?:a|an)\\s+(?:new\\s+)?(.+?)\\s+column" + AFTER_COLUMN);
    private static final Pattern NOT_A_COLUMN_NAME = Text.pattern("^(?:new|another|empty|blank|extra|more)$");
    private static final Pattern RENAME_COLUMN =
            Text.pattern("\\b(?:rename|change)\\s+(?:the\\s+)?(.+?)\\s+(?:column|header)(?:\\s+header)?\\s+to\\s+(.+)$");
    private static final Pattern CLEAR_COLUMN = Text.pattern("\\bclear\\s+(?:the\\s+values\\s+in\\s+)?column\\s+([A-Z]{1,3})\\b");
    private static final Pattern CLEAR_RANGE =
            Text.pattern("\\bclear\\s+(?:the\\s+values\\s+in\\s+)?([A-Z]{1,3}\\d+(?::[A-Z]{1,3}\\d+)?)\\b");
    private static final Pattern FIRST_ROW = Text.pattern("\\bfirst row\\b");
    private static final Pattern HEADER_FORMAT = Text.pattern("\\b(bold|header)");

    private static final Pattern SUMMARY_REQUEST = Text.pattern("\\b(summar\\w*|analy[sz]\\w*|insights?|overview)\\b");
    private static final Pattern STRUCTURE_REQUEST =
            Text.pattern("\\b(how many|what columns|which columns|columns does|tabs?|structure)\\b");
    private static final Pattern NAMED_RANGE = Text.pattern("\\b([A-Z]{1,3}\\d+:[A-Z]{1,3}\\d+)\\b");
    private static final Map<String, Integer> COUNT_WORDS = Map.of("one", 1, "two", 2, "three", 3, "four", 4, "five", 5,
            "six", 6, "seven", 7, "eight", 8, "nine", 9, "ten", 10);
    private static final Pattern ROW_COUNT =
            Text.pattern("\\b(\\d{1,3}|one|two|three|four|five|six|seven|eight|nine|ten)\\s+(?:data\\s+)?rows?\\b");
    private static final Pattern TOP_ROW = Text.pattern("\\b(?:first|top)\\s+(?:data\\s+)?row\\b");
    private static final Pattern EVERY_ROW = Text.pattern("\\b(?:all|every|entire|whole)\\b(?:\\s+(?:the|of\\s+the))?\\s+"
            + "(?:rows?|data|sheet|spreadsheet|tab|records?)\\b|\\beverything\\b");

    record Plan(String summary, List<SheetOperation> operations, String clarificationQuestion) {

        private static Plan of(String summary, SheetOperation... operations) {
            return new Plan(summary, List.of(operations), null);
        }
    }

    private interface Rule extends BiFunction<String, List<TabSummary>, Plan> {
    }

    private static final List<Rule> MODIFICATIONS = List.of(
            SheetPlanner::renameSpreadsheet,
            SheetPlanner::renameTab,
            SheetPlanner::addTab,
            SheetPlanner::deleteTab,
            SheetPlanner::addRows,
            SheetPlanner::addColumn,
            SheetPlanner::renameColumn,
            SheetPlanner::clearValues,
            SheetPlanner::formatHeader);

    private SheetPlanner() {
    }

    static Plan plan(String request, SheetAction.Kind kind, SpreadsheetSummary spreadsheet) {
        String instruction = Text.trim(request);
        List<TabSummary> tabs = spreadsheet == null ? List.of() : spreadsheet.tabs();
        return switch (kind) {
            case CREATE -> create(instruction);
            case READ -> read(instruction, tabs);
            default -> modify(instruction, tabs);
        };
    }

    static String summarize(String spreadsheetTitle, SheetTable table, String label) {
        List<String> header = table.values().isEmpty() ? List.of() : table.values().get(0);
        List<List<String>> rows = table.values().stream().skip(1).toList();
        String coverage = table.truncated()
                ? " (only the first " + table.values().size() + " of " + table.totalRows() + " rows were read)" : "";
        List<String> columns = new ArrayList<>();
        for (int column = 0; column < header.size(); column++) {
            int index = column;
            long filled = rows.stream().filter(row -> index < row.size() && !Text.trim(row.get(index)).isEmpty()).count();
            String name = Text.trim(header.get(column));
            columns.add((name.isEmpty() ? A1Notation.columnLetters(column) : name) + ": " + filled + " filled");
        }
        String overview = Text.quoted(spreadsheetTitle) + " has " + Text.plural(rows.size(), "row") + " below the header row in "
                + label.split(" · ")[0] + coverage + ".";
        return columns.isEmpty() ? overview : overview + " Values per column: " + String.join(", ", columns) + ".";
    }

    private static Plan create(String instruction) {
        Matcher columns = Text.match(COLUMN_LIST, instruction);
        List<String> headers = columns == null ? List.of() : splitList(columns.group(1));
        Matcher tab = Text.match(TAB_NAME, instruction);
        String naming = FROM_TAB_NAME.matcher(FROM_COLUMNS.matcher(instruction).replaceFirst("")).replaceFirst("");
        String title = spreadsheetTitle(naming);
        return Plan.of("Create the spreadsheet " + Text.quoted(title)
                        + (headers.isEmpty() ? "" : " with " + headers.size() + " columns") + ".",
                new SheetOperation.CreateSpreadsheet(title, List.of(new SheetOperation.TabBlueprint(
                        tab == null ? DEFAULT_TAB : titleCase(tab.group(1)), headers.isEmpty() ? null : headers, null))));
    }

    private static String spreadsheetTitle(String instruction) {
        Matcher named = Text.match(NAME, instruction);
        if (named != null) {
            return titleCase(named.group(1));
        }
        Matcher purpose = Text.match(PURPOSE, instruction);
        return purpose == null ? DEFAULT_TITLE : titleCase(TITLE_SUFFIX.matcher(purpose.group(1)).replaceFirst(""));
    }

    private static Plan modify(String instruction, List<TabSummary> tabs) {
        return MODIFICATIONS.stream().map(rule -> rule.apply(instruction, tabs)).filter(Objects::nonNull).findFirst()
                .orElseGet(() -> new Plan("No change prepared.", List.of(), "Which change should I make to the Google Sheet?"
                        + " For example: add a column called Phone, rename a tab, or add 20 rows."));
    }

    private static Plan renameSpreadsheet(String instruction, List<TabSummary> tabs) {
        Matcher match = Text.match(RENAME_SPREADSHEET, instruction);
        if (match == null) {
            return null;
        }
        String title = titleCase(match.group(1));
        return Plan.of("Renamed the spreadsheet to " + Text.quoted(title) + ".", new SheetOperation.RenameSpreadsheet(title));
    }

    private static Plan renameTab(String instruction, List<TabSummary> tabs) {
        Matcher byKeyword = Text.match(RENAME_TAB, instruction);
        Matcher explicit = byKeyword == null ? Text.match(RENAME_TAB_REVERSED, instruction) : byKeyword;
        if (explicit != null) {
            return renameTab(clean(explicit.group(1)), explicit.group(2));
        }
        Matcher byTitle = Text.match(RENAME_SOMETHING, instruction);
        TabSummary named = byTitle == null ? null : tabs.stream()
                .filter(tab -> tab.title().equalsIgnoreCase(clean(byTitle.group(1)))).findFirst().orElse(null);
        if (named != null) {
            return renameTab(named.title(), byTitle.group(2));
        }
        Matcher onlyTab = Text.match(RENAME_ONLY_TAB, instruction);
        if (onlyTab == null || tabs.isEmpty()) {
            return null;
        }
        String title = titleCase(onlyTab.group(1));
        return Plan.of("Renamed the tab to " + Text.quoted(title) + ".", new SheetOperation.RenameTab(tabs.get(0).title(), title));
    }

    private static Plan renameTab(String tab, String newName) {
        String title = titleCase(newName);
        return Plan.of("Renamed the tab " + Text.quoted(tab) + " to " + Text.quoted(title) + ".",
                new SheetOperation.RenameTab(tab, title));
    }

    private static Plan addTab(String instruction, List<TabSummary> tabs) {
        Matcher match = Text.match(ADD_TAB, instruction);
        if (match == null) {
            return null;
        }
        String title = titleCase(match.group(1));
        return Plan.of("Added the tab " + Text.quoted(title) + ".", new SheetOperation.AddTab(title));
    }

    private static Plan deleteTab(String instruction, List<TabSummary> tabs) {
        Matcher match = Text.match(DELETE_TAB, instruction);
        if (match == null) {
            return null;
        }
        String title = clean(match.group(1));
        return Plan.of("Deleted the tab " + Text.quoted(title) + ".", new SheetOperation.DeleteTab(title));
    }

    private static Plan addRows(String instruction, List<TabSummary> tabs) {
        Matcher match = Text.match(ADD_ROWS, instruction);
        if (match == null) {
            return null;
        }
        int count = Integer.parseInt(match.group(1));
        return Plan.of("Added " + count + " empty rows.", new SheetOperation.InsertRows(null, null, count));
    }

    private static Plan addColumn(String instruction, List<TabSummary> tabs) {
        Matcher called = Text.match(ADD_COLUMN_CALLED, instruction);
        Matcher match = called == null ? Text.match(ADD_NAMED_COLUMN, instruction) : called;
        if (match == null || called == null && Text.found(NOT_A_COLUMN_NAME, clean(match.group(1)))) {
            return null;
        }
        String title = titleCase(match.group(1));
        List<String> headers = headers(tabs);
        int anchor = match.group(2) == null ? -1 : headerIndex(headers, clean(match.group(2)));
        if (anchor < 0) {
            return Plan.of("Added the column " + Text.quoted(title) + ".", writeHeader(headers.size(), title));
        }
        return Plan.of("Added the column " + Text.quoted(title) + " after " + Text.quoted(headers.get(anchor)) + ".",
                new SheetOperation.InsertColumns(null, A1Notation.columnLetters(anchor + 1), 1), writeHeader(anchor + 1, title));
    }

    private static Plan renameColumn(String instruction, List<TabSummary> tabs) {
        Matcher match = Text.match(RENAME_COLUMN, instruction);
        List<String> headers = headers(tabs);
        int index = match == null ? -1 : headerIndex(headers, clean(match.group(1)));
        if (index < 0) {
            return null;
        }
        String header = clean(match.group(2));
        return Plan.of("Renamed the " + Text.quoted(headers.get(index)) + " column to " + Text.quoted(header) + ".",
                writeHeader(index, header));
    }

    private static Plan clearValues(String instruction, List<TabSummary> tabs) {
        Matcher column = Text.match(CLEAR_COLUMN, instruction);
        if (column != null) {
            String letters = Text.upper(column.group(1));
            return Plan.of("Cleared the values in column " + letters + ".",
                    new SheetOperation.ClearRange(null, letters + "2:" + letters));
        }
        Matcher cells = Text.match(CLEAR_RANGE, instruction);
        if (cells == null) {
            return null;
        }
        String range = Text.upper(cells.group(1));
        return Plan.of("Cleared the values in " + range + ".", new SheetOperation.ClearRange(null, range));
    }

    private static Plan formatHeader(String instruction, List<TabSummary> tabs) {
        if (!Text.found(FIRST_ROW, instruction) || !Text.found(HEADER_FORMAT, instruction)) {
            return null;
        }
        return Plan.of("Formatted the first row as a bold header.",
                new SheetOperation.FormatCells(null, "1:1", true, null, null, null, null));
    }

    private static Plan read(String instruction, List<TabSummary> tabs) {
        boolean summarize = Text.found(SUMMARY_REQUEST, instruction);
        Matcher namedRange = Text.match(NAMED_RANGE, instruction);
        if (namedRange != null) {
            String range = Text.upper(namedRange.group(1));
            return Plan.of("Read " + range + ".", readRange(range, summarize));
        }
        if (!summarize && Text.found(STRUCTURE_REQUEST, instruction)) {
            return Plan.of("Read the spreadsheet structure.", new SheetOperation.GetSpreadsheet());
        }
        List<String> headers = headers(tabs);
        Integer requested = requestedRows(instruction);
        int rows = requested != null ? requested : summarize ? SheetTable.MAX_ROWS : DEFAULT_READ_ROWS;
        int column = requestedColumn(instruction, headers);
        int width = tabs.isEmpty() ? MAX_READ_COLUMNS : Math.min(Math.max(1, headers.size()), MAX_READ_COLUMNS);
        boolean everyRow = requested == null && !summarize && (column >= 0 || Text.found(EVERY_ROW, instruction));
        String range = A1Notation.columnLetters(Math.max(column, 0)) + "1:"
                + A1Notation.columnLetters(column >= 0 ? column : width - 1) + (everyRow ? "" : String.valueOf(rows + 1));
        String subject = column >= 0 ? "the " + Text.quoted(headers.get(column)) + " column"
                : everyRow ? "every row" : "the first " + rows + " rows";
        return Plan.of((summarize ? "Read and summarized " : "Read ") + subject + ".", readRange(range, summarize));
    }

    private static Integer requestedRows(String instruction) {
        Matcher count = Text.match(ROW_COUNT, instruction);
        if (count != null) {
            Integer word = COUNT_WORDS.get(Text.lower(count.group(1)));
            return word == null ? Integer.valueOf(count.group(1)) : word;
        }
        return Text.found(TOP_ROW, instruction) ? 1 : null;
    }

    private static int requestedColumn(String instruction, List<String> headers) {
        String lowered = Text.lower(instruction);
        int best = -1;
        for (int index = 0; index < headers.size(); index++) {
            String name = Text.lower(Text.trim(headers.get(index)));
            boolean mentioned = !name.isEmpty() && (lowered.contains(name + " column") || lowered.contains("column " + name)
                    || lowered.contains(name + " values"));
            if (mentioned && (best < 0 || headers.get(index).length() > headers.get(best).length())) {
                best = index;
            }
        }
        return best;
    }

    private static SheetOperation readRange(String range, boolean summarize) {
        return new SheetOperation.ReadRange(null, range, summarize ? true : null, null);
    }

    private static SheetOperation writeHeader(int column, String title) {
        return new SheetOperation.WriteRange(null, A1Notation.columnLetters(column) + "1", List.of(List.of(title)));
    }

    private static List<String> headers(List<TabSummary> tabs) {
        return tabs.isEmpty() ? List.of() : tabs.get(0).headers();
    }

    private static int headerIndex(List<String> headers, String name) {
        return headers.stream().map(Text::lower).toList().indexOf(Text.lower(name));
    }

    private static List<String> splitList(String text) {
        return Arrays.stream(LIST_SEPARATOR.split(text)).map(SheetPlanner::clean).filter(entry -> !entry.isEmpty()).toList();
    }

    private static String titleCase(String text) {
        return Arrays.stream(clean(text).split("\\s+")).map(Text::capitalize).collect(Collectors.joining(" "));
    }

    private static String clean(String text) {
        return Text.trim(QUOTES.matcher(Text.trim(text)).replaceAll(""));
    }
}
