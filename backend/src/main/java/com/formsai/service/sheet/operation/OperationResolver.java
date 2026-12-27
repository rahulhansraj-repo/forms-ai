package com.formsai.service.sheet.operation;

import com.formsai.exception.ValidationException;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetOperation.Alignment;
import com.formsai.model.sheet.SheetOperation.Dimension;
import com.formsai.model.sheet.SheetOperation.FormatCells;
import com.formsai.model.sheet.SheetStep;
import com.formsai.model.sheet.SheetStep.InputMode;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.util.A1Notation;
import java.util.List;

public final class OperationResolver implements SheetOperation.Visitor<List<SheetStep>> {

    private final List<Tab> tabs;

    public OperationResolver(List<Tab> tabs) {
        this.tabs = tabs;
    }

    public List<SheetStep> resolve(SheetOperation operation) {
        return operation.accept(this);
    }

    @Override
    public List<SheetStep> visit(SheetOperation.CreateSpreadsheet operation) {
        throw new ValidationException("A spreadsheet can only be created once per action.");
    }

    @Override
    public List<SheetStep> visit(SheetOperation.LinkExistingSpreadsheet operation) {
        throw new ValidationException("A spreadsheet can only be connected by a connect action.");
    }

    @Override
    public List<SheetStep> visit(SheetOperation.UpdateRecord operation) {
        throw new ValidationException("A record can only be updated after it has been found in the spreadsheet data.");
    }

    @Override
    public List<SheetStep> visit(SheetOperation.RenameSpreadsheet operation) {
        return List.of(new SheetStep.Structure(BatchRequests.renameSpreadsheet(operation.title())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.GetSpreadsheet operation) {
        return List.of(new SheetStep.Inspect());
    }

    @Override
    public List<SheetStep> visit(SheetOperation.ReadRange operation) {
        return List.of(new SheetStep.Read(qualified(operation.sheet(), operation.range()),
                Boolean.TRUE.equals(operation.explicitRange())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.RangeWrite operation) {
        String range = sizedToFit(operation.range(), operation.values());
        return List.of(new SheetStep.Write(qualified(operation.sheet(), range), operation.values(), InputMode.RAW));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.AppendRows operation) {
        return List.of(new SheetStep.Append(qualified(operation.sheet(), "A1"), operation.values()));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.ClearRange operation) {
        return List.of(new SheetStep.Clear(qualified(operation.sheet(), operation.range())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.AddTab operation) {
        requireTitleFree(operation.title(), null);
        return List.of(new SheetStep.Structure(BatchRequests.addTab(operation.title())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.RenameTab operation) {
        Tab tab = tab(operation.sheet());
        requireTitleFree(operation.newTitle(), tab);
        return List.of(new SheetStep.Structure(BatchRequests.renameTab(tab.sheetId(), operation.newTitle())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.DeleteTab operation) {
        Tab tab = tab(operation.sheet());
        if (tabs.size() <= 1) {
            throw new ValidationException("A spreadsheet must keep at least one tab, so this tab cannot be deleted.");
        }
        return List.of(new SheetStep.Structure(BatchRequests.deleteTab(tab.sheetId())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.InsertRows operation) {
        int sheetId = tab(operation.sheet()).sheetId();
        return List.of(new SheetStep.Structure(operation.beforeRow() == null
                ? BatchRequests.append(sheetId, Dimension.ROWS, operation.count())
                : BatchRequests.insert(sheetId, Dimension.ROWS, operation.beforeRow() - 1, operation.count())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.InsertColumns operation) {
        int sheetId = tab(operation.sheet()).sheetId();
        return List.of(new SheetStep.Structure(operation.beforeColumn() == null
                ? BatchRequests.append(sheetId, Dimension.COLUMNS, operation.count())
                : BatchRequests.insert(sheetId, Dimension.COLUMNS, A1Notation.columnIndex(operation.beforeColumn()),
                        operation.count())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.DeleteRows operation) {
        return List.of(new SheetStep.Structure(BatchRequests.delete(tab(operation.sheet()).sheetId(), Dimension.ROWS,
                operation.startRow() - 1, operation.count())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.DeleteColumns operation) {
        return List.of(new SheetStep.Structure(BatchRequests.delete(tab(operation.sheet()).sheetId(), Dimension.COLUMNS,
                A1Notation.columnIndex(operation.startColumn()), operation.count())));
    }

    @Override
    public List<SheetStep> visit(FormatCells operation) {
        return List.of(new SheetStep.Structure(BatchRequests.format(tab(operation.sheet()).sheetId(), operation)));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.Resize operation) {
        boolean startsWithDigit = Character.isDigit(operation.start().charAt(0));
        if (startsWithDigit != (operation.dimension() == Dimension.ROWS)) {
            throw new ValidationException("Use a row number for rows and a column letter for columns.");
        }
        int startIndex = startsWithDigit ? Integer.parseInt(operation.start()) - 1 : A1Notation.columnIndex(operation.start());
        return List.of(new SheetStep.Structure(BatchRequests.resize(tab(operation.sheet()).sheetId(), operation.dimension(),
                startIndex, operation.count(), operation.pixelSize())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.SetHeaderRow operation) {
        Tab tab = tab(operation.sheet());
        String range = "A1:" + A1Notation.columnLetters(operation.headers().size() - 1) + "1";
        FormatCells boldHeader = new FormatCells(tab.title(), "1:1", true, null, null, null, (Alignment) null);
        return List.of(
                new SheetStep.Write(A1Notation.qualify(tab.title(), range), List.of(operation.headers()), InputMode.RAW),
                new SheetStep.Structure(BatchRequests.format(tab.sheetId(), boldHeader)),
                new SheetStep.Structure(BatchRequests.freezeHeaderRow(tab.sheetId())));
    }

    @Override
    public List<SheetStep> visit(SheetOperation.SetFormula operation) {
        return List.of(new SheetStep.Write(qualified(operation.sheet(), operation.cell()),
                List.of(List.of(operation.formula())), InputMode.USER_ENTERED));
    }

    private Tab tab(String title) {
        Tab tab = Tab.findOrFirst(tabs, title);
        if (tab == null) {
            throw new ValidationException(title == null
                    ? "This spreadsheet has no tabs."
                    : "There is no tab called “" + title + "” in this spreadsheet.");
        }
        return tab;
    }

    private String qualified(String title, String range) {
        return A1Notation.qualify(tab(title).title(), range);
    }

    private void requireTitleFree(String title, Tab except) {
        if (tabs.stream().anyMatch(tab -> tab != except && tab.title().equalsIgnoreCase(title))) {
            throw new ValidationException("A tab called “" + title + "” already exists.");
        }
    }

    private String sizedToFit(String range, List<List<String>> values) {
        A1Notation.Bounds bounds = A1Notation.bounds(range);
        int startColumn = bounds.startColumn() == null ? 0 : bounds.startColumn();
        int startRow = bounds.startRow() == null ? 1 : bounds.startRow() + 1;
        int width = Math.max(1, values.stream().mapToInt(List::size).max().orElse(1));
        return A1Notation.columnLetters(startColumn) + startRow + ":"
                + A1Notation.columnLetters(startColumn + width - 1) + (startRow + values.size() - 1);
    }
}
