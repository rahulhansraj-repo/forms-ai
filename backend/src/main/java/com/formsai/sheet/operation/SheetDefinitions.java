package com.formsai.sheet.operation;

import static com.formsai.common.validation.Schemas.bool;
import static com.formsai.common.validation.Schemas.integer;
import static com.formsai.common.validation.Schemas.list;
import static com.formsai.common.validation.Schemas.nullable;
import static com.formsai.common.validation.Schemas.object;
import static com.formsai.common.validation.Schemas.oneOf;
import static com.formsai.common.validation.Schemas.oneOfTypes;
import static com.formsai.common.validation.Schemas.scalarText;
import static com.formsai.common.validation.Schemas.strictObject;
import static com.formsai.common.validation.Schemas.trimmedText;
import static com.formsai.common.validation.Schemas.variant;

import com.formsai.common.validation.Schema;
import com.formsai.sheet.operation.SheetOperation.Alignment;
import com.formsai.sheet.operation.SheetOperation.Dimension;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class SheetDefinitions {

    public static final int MAX_COLUMNS = 50;
    private static final int MAX_TITLE = 100;
    private static final int MAX_CELL = 5000;
    private static final int MAX_ROWS = 500;
    private static final int MAX_INSERTED_ROWS = 1000;
    private static final int MAX_INSERTED_COLUMNS = 100;
    private static final int MAX_OPERATIONS = 20;
    private static final int MAX_ROW_NUMBER = 10_000_000;

    private static final Pattern COLOR = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern ROW_OR_COLUMN = Pattern.compile("[A-Z]{1,3}|[1-9]\\d{0,6}");

    private static final Schema TITLE = trimmedText().min(1, "A title is required.").max(MAX_TITLE)
            .matching(value -> value.chars().noneMatch(code -> code < 32 || code == 127),
                    "Titles cannot contain control characters.");
    private static final Schema RANGE = trimmedText().upperCase()
            .matching(A1Notation::isRange, "Use A1 notation for ranges, for example A1:D20.");
    private static final Schema CELL = trimmedText().upperCase()
            .matching(A1Notation::isCell, "Use a single cell in A1 notation, for example C2.");
    private static final Schema COLUMN = trimmedText().upperCase()
            .matching(A1Notation::isColumn, "Use a column letter, for example C.");
    private static final Schema COLOR_VALUE = trimmedText()
            .matching(value -> COLOR.matcher(value).matches(), "Colors must be hex values such as #FFAA00.");
    private static final Schema CELL_VALUE = scalarText().max(MAX_CELL);
    private static final Schema VALUES = list(list(CELL_VALUE, 0, MAX_COLUMNS), 1, MAX_ROWS, "At least one row is required.");
    private static final Schema HEADERS =
            list(scalarText().max(MAX_CELL).trimmed().min(1, "Headers cannot be empty."), 1, MAX_COLUMNS);
    private static final Schema ROW_NUMBER = integer(1, MAX_ROW_NUMBER);
    private static final Schema ROW_COUNT = integer(1, MAX_INSERTED_ROWS);
    private static final Schema COLUMN_COUNT = integer(1, MAX_INSERTED_COLUMNS);

    private static final Schema OPERATION = oneOfTypes(
            variant("CREATE_SPREADSHEET").required("title", TITLE)
                    .required("tabs", list(strictObject().required("title", TITLE).optional("headers", HEADERS)
                            .optional("rows", VALUES), 1, 10)),
            variant("GET_SPREADSHEET"),
            variant("READ_RANGE").optional("sheet", TITLE).required("range", RANGE).optional("summarize", bool()),
            variant("WRITE_RANGE").optional("sheet", TITLE).required("range", RANGE).required("values", VALUES),
            variant("UPDATE_RANGE").optional("sheet", TITLE).required("range", RANGE).required("values", VALUES),
            variant("APPEND_ROWS").optional("sheet", TITLE).required("values", VALUES),
            variant("CLEAR_RANGE").optional("sheet", TITLE).required("range", RANGE),
            variant("ADD_SHEET").required("title", TITLE),
            variant("RENAME_SHEET").required("sheet", TITLE).required("newTitle", TITLE),
            variant("DELETE_SHEET_TAB").required("sheet", TITLE),
            variant("INSERT_ROWS").optional("sheet", TITLE).optional("beforeRow", ROW_NUMBER).required("count", ROW_COUNT),
            variant("INSERT_COLUMNS").optional("sheet", TITLE).optional("beforeColumn", COLUMN).required("count", COLUMN_COUNT),
            variant("DELETE_ROWS").optional("sheet", TITLE).required("startRow", ROW_NUMBER).required("count", ROW_COUNT),
            variant("DELETE_COLUMNS").optional("sheet", TITLE).required("startColumn", COLUMN).required("count", COLUMN_COUNT),
            variant("UPDATE_CELL_FORMAT").optional("sheet", TITLE).required("range", RANGE)
                    .optional("bold", bool()).optional("italic", bool())
                    .optional("backgroundColor", COLOR_VALUE).optional("textColor", COLOR_VALUE)
                    .optional("horizontalAlignment", oneOf(Alignment.class))
                    .when(format -> Stream.of("bold", "italic", "backgroundColor", "textColor", "horizontalAlignment")
                            .anyMatch(format::has), "A format change needs at least one formatting property."),
            variant("UPDATE_DIMENSION_SIZE").optional("sheet", TITLE).required("dimension", oneOf(Dimension.class))
                    .required("start", trimmedText().upperCase().matching(value -> ROW_OR_COLUMN.matcher(value).matches(),
                            "Use a column letter or a row number."))
                    .required("count", COLUMN_COUNT).required("pixelSize", integer(10, 1000)),
            variant("SET_HEADER_ROW").optional("sheet", TITLE).required("headers", HEADERS),
            variant("SET_FORMULA").optional("sheet", TITLE).required("cell", CELL)
                    .required("formula", trimmedText().min(2).max(MAX_CELL)
                            .matching(value -> value.startsWith("="), "Formulas must start with =.")),
            variant("UPDATE_SPREADSHEET_TITLE").required("title", TITLE),
            variant("UPDATE_RECORD").optional("sheet", TITLE)
                    .required("match", strictObject().optional("column", TITLE).required("value", trimmedText().min(1).max(200)))
                    .required("changes", list(strictObject().required("column", TITLE).required("value", CELL_VALUE)
                            .optional("from", CELL_VALUE), 1, MAX_COLUMNS)));

    public static final Schema PLAN = object()
            .required("summary", trimmedText().min(1).max(300))
            .required("operations", list(OPERATION, 0, MAX_OPERATIONS))
            .optional("clarificationQuestion", nullable(trimmedText().min(1).max(500)));

    private SheetDefinitions() {
    }
}
