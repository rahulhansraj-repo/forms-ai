package com.formsai.service.sheet;

import com.formsai.client.google.GoogleSheetsClient;
import com.formsai.client.google.GoogleSheetsClient.Snapshot;
import com.formsai.exception.SheetsException;
import com.formsai.model.sheet.SheetGrid;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.util.A1Notation;
import com.formsai.util.Text;
import com.formsai.validation.SheetDefinitions;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
public class SpreadsheetReader {

    private static final String LAST_COLUMN = A1Notation.columnLetters(SheetDefinitions.MAX_COLUMNS - 1);

    private final GoogleSheetsClient sheets;

    SpreadsheetReader(GoogleSheetsClient sheets) {
        this.sheets = sheets;
    }

    Snapshot inspect(String accessToken, String spreadsheetId) {
        Snapshot snapshot = sheets.getSpreadsheet(accessToken, spreadsheetId);
        List<Tab> tabs = snapshot.tabs();
        List<List<List<String>>> headerRows = sheets.readRanges(accessToken, spreadsheetId, tabs.stream()
                .map(tab -> A1Notation.qualify(tab.title(), "A1:" + LAST_COLUMN + "1")).toList());
        List<Tab> withHeaders = IntStream.range(0, tabs.size()).mapToObj(index -> {
            boolean hasHeaders = index < headerRows.size() && !headerRows.get(index).isEmpty();
            return tabs.get(index).withHeaders(hasHeaders ? trimmed(headerRows.get(index).get(0)) : List.of());
        }).toList();
        return new Snapshot(snapshot.spreadsheetId(), snapshot.title(), snapshot.url(), withHeaders);
    }

    Snapshot open(String accessToken, String spreadsheetId) {
        try {
            return inspect(accessToken, spreadsheetId);
        } catch (SheetsException error) {
            if (error.httpStatus() == 403 || error.httpStatus() == 404) {
                throw new SheetsException("Your Google account cannot open this Google Sheet. Check that the link is correct "
                        + "and that the spreadsheet is shared with your Google account, then try again.", error.httpStatus(), error);
            }
            throw error;
        }
    }

    public List<Tab> readTabs(String accessToken, String spreadsheetId) {
        return sheets.getSpreadsheet(accessToken, spreadsheetId).tabs();
    }

    public SheetGrid readGrid(String accessToken, String spreadsheetId, Tab tab) {
        int width = Math.min(Math.max(tab.columnCount(), 1), SheetDefinitions.MAX_COLUMNS);
        int height = Math.max(tab.rowCount(), 1);
        List<List<String>> rows = sheets.readValues(accessToken, spreadsheetId,
                A1Notation.qualify(tab.title(), "A1:" + A1Notation.columnLetters(width - 1) + height));
        return rows.isEmpty()
                ? new SheetGrid(List.of(), List.of())
                : new SheetGrid(trimmed(rows.get(0)), rows.subList(1, rows.size()));
    }

    private static List<String> trimmed(List<String> cells) {
        return cells.stream().map(Text::trim).toList();
    }
}
