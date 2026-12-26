package com.formsai.sheet.record;

import static com.formsai.common.Text.quoted;

import com.formsai.common.error.ValidationException;
import com.formsai.sheet.Spreadsheet.Tab;
import com.formsai.sheet.SpreadsheetReader;
import com.formsai.sheet.operation.A1Notation;
import com.formsai.sheet.operation.SheetOperation.RecordTarget;
import com.formsai.sheet.operation.SheetOperation.UpdateRecord;
import com.formsai.sheet.record.RecordLocator.Found;
import com.formsai.sheet.record.RecordLocator.Lookup;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RecordWriter {

    public record CellWrite(String range, String value) {
    }

    private final SpreadsheetReader reader;

    RecordWriter(SpreadsheetReader reader) {
        this.reader = reader;
    }

    public List<CellWrite> locate(String accessToken, String spreadsheetId, List<Tab> tabs, UpdateRecord operation) {
        RecordTarget target = operation.target();
        if (target == null) {
            throw new ValidationException("This record update was not prepared from the spreadsheet data, so it was not applied.");
        }
        String label = target.label();
        Tab tab = Tab.findOrFirst(tabs, operation.sheet());
        if (tab == null) {
            throw new ValidationException("The " + quoted(operation.sheet() == null ? "first" : operation.sheet())
                    + " tab no longer exists, so " + label + "'s record was not updated.");
        }
        SheetGrid grid = reader.readGrid(accessToken, spreadsheetId, tab);
        Lookup lookup = Lookup.byValue(operation.match().column(), operation.match().value());
        if (!(RecordLocator.locate(grid, lookup) instanceof Found found) || !found.exact()) {
            throw new ValidationException(label + "'s record could not be found in " + quoted(tab.title())
                    + " any more, so it was not updated. Ask again to prepare a new update.");
        }
        return target.changes().stream().map(change -> {
            Integer column = HeaderMatcher.find(grid.headers(), change.column());
            if (column == null) {
                throw new ValidationException("The " + quoted(change.column()) + " column no longer exists in "
                        + quoted(tab.title()) + ", so " + label + "'s record was not updated.");
            }
            String current = SheetGrid.cell(found.cells(), column);
            if (!Words.same(current, change.from())) {
                throw new ValidationException(label + "'s " + change.column() + " changed in Google Sheets since this update"
                        + " was prepared (it is now " + quoted(current.isEmpty() ? "empty" : current)
                        + "), so it was not updated. Ask again to prepare a new update.");
            }
            String cell = A1Notation.columnLetters(column) + found.row();
            return new CellWrite(A1Notation.qualify(tab.title(), cell), change.to());
        }).toList();
    }
}
