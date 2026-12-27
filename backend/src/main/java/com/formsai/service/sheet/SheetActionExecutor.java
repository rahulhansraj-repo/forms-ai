package com.formsai.service.sheet;

import com.formsai.client.google.GoogleSheetsClient;
import com.formsai.client.google.GoogleSheetsClient.Snapshot;
import com.formsai.exception.AppException;
import com.formsai.exception.ValidationException;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.SheetOperation;
import com.formsai.model.sheet.SheetOperation.AppendRows;
import com.formsai.model.sheet.SheetOperation.CreateSpreadsheet;
import com.formsai.model.sheet.SheetOperation.LinkExistingSpreadsheet;
import com.formsai.model.sheet.SheetOperation.SetHeaderRow;
import com.formsai.model.sheet.SheetOperation.UpdateRecord;
import com.formsai.model.sheet.SheetStep;
import com.formsai.model.sheet.SheetStep.InputMode;
import com.formsai.model.sheet.SheetTable;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.model.sheet.Spreadsheet.Origin;
import com.formsai.model.sheet.Spreadsheet.Tab;
import com.formsai.model.sheet.SpreadsheetLink;
import com.formsai.repository.SheetActionRepository;
import com.formsai.repository.SpreadsheetRepository;
import com.formsai.service.sheet.SheetActionVerifier.WrittenRange;
import com.formsai.service.sheet.operation.OperationResolver;
import com.formsai.service.sheet.record.RecordWriter;
import com.formsai.util.AppClock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class SheetActionExecutor {

    record Outcome(SheetAction action, Spreadsheet spreadsheet, SheetTable table) {
    }

    private record Target(SheetAction action, Spreadsheet spreadsheet) {
    }

    private final GoogleSheetsClient sheets;
    private final SpreadsheetReader reader;
    private final SheetActionVerifier verifier;
    private final RecordWriter records;
    private final SpreadsheetRepository spreadsheets;
    private final SheetActionRepository actions;
    private final TransactionTemplate transactions;
    private final AppClock clock;

    SheetActionExecutor(GoogleSheetsClient sheets, SpreadsheetReader reader, SheetActionVerifier verifier, RecordWriter records,
                        SpreadsheetRepository spreadsheets, SheetActionRepository actions, TransactionTemplate transactions,
                        AppClock clock) {
        this.sheets = sheets;
        this.reader = reader;
        this.verifier = verifier;
        this.records = records;
        this.spreadsheets = spreadsheets;
        this.actions = actions;
        this.transactions = transactions;
        this.clock = clock;
    }

    Outcome execute(String accessToken, SheetAction action) {
        if (action.kind() == SheetAction.Kind.LINK) {
            return link(accessToken, action);
        }
        Target target = action.kind() == SheetAction.Kind.CREATE ? ensureCreated(accessToken, action) : loadTarget(action);
        Spreadsheet spreadsheet = target.spreadsheet();
        Run run = new Run(accessToken, spreadsheet.googleSpreadsheetId());
        executableOperations(target.action().operations()).forEach(run::perform);
        run.flush();
        Snapshot current = reader.inspect(accessToken, spreadsheet.googleSpreadsheetId());
        verifier.verify(accessToken, target.action().operations(), current, run.writes);
        Spreadsheet synchronizedCopy = spreadsheet.synchronize(current.title(), current.url(), current.tabs(), clock.now());
        spreadsheets.update(synchronizedCopy);
        return new Outcome(target.action(), synchronizedCopy,
                run.inspectionRequested ? SheetTable.ofStructure(current.tabs()) : run.table);
    }

    private Target ensureCreated(String accessToken, SheetAction action) {
        if (action.spreadsheetId() != null) {
            return loadTarget(action);
        }
        CreateSpreadsheet creation = action.find(CreateSpreadsheet.class).orElseThrow(() ->
                new ValidationException("This action does not describe a spreadsheet to create."));
        Snapshot created = sheets.createSpreadsheet(accessToken, creation.title(),
                creation.tabs().stream().map(SheetOperation.TabBlueprint::title).toList());
        Instant now = clock.now();
        Spreadsheet spreadsheet = Spreadsheet.open(action.userId(), action.conversationId(), created.spreadsheetId(),
                created.url(), created.title(), created.tabs(), Origin.CREATED_BY_FORMS_AI, now);
        SheetAction attached = action.attachSpreadsheet(spreadsheet.id(), now);
        transactions.executeWithoutResult(status -> {
            spreadsheets.insert(spreadsheet);
            actions.update(attached);
        });
        return new Target(attached, spreadsheet);
    }

    private Outcome link(String accessToken, SheetAction action) {
        String requestedId = action.linkTarget().map(LinkExistingSpreadsheet::spreadsheetId)
                .filter(SpreadsheetLink::isValidId).orElseThrow(() ->
                        new ValidationException("This action does not describe a Google Sheet to connect."));
        Snapshot found = reader.open(accessToken, requestedId);
        String url = SpreadsheetLink.canonicalUrl(found.spreadsheetId());
        Instant now = clock.now();
        Spreadsheet known = spreadsheets.findInConversation(action.conversationId(), found.spreadsheetId()).orElse(null);
        Spreadsheet spreadsheet = known == null
                ? Spreadsheet.open(action.userId(), action.conversationId(), found.spreadsheetId(), url, found.title(),
                        found.tabs(), Origin.LINKED_EXISTING, now)
                : known.synchronize(found.title(), url, found.tabs(), now).activate(now);
        SheetAction attached = action.attachSpreadsheet(spreadsheet.id(), now);
        transactions.executeWithoutResult(status -> {
            if (known == null) {
                spreadsheets.insert(spreadsheet);
            } else {
                spreadsheets.update(spreadsheet);
            }
            actions.update(attached);
        });
        return new Outcome(attached, spreadsheet, null);
    }

    private Target loadTarget(SheetAction action) {
        Spreadsheet spreadsheet = action.spreadsheetId() == null ? null
                : spreadsheets.findOwned(action.spreadsheetId(), action.userId()).orElse(null);
        if (spreadsheet == null) {
            throw AppException.notFound("The Google Sheet for this action");
        }
        return new Target(action, spreadsheet);
    }

    private static List<SheetOperation> executableOperations(List<SheetOperation> operations) {
        return operations.stream().flatMap(operation -> operation instanceof CreateSpreadsheet creation
                ? creation.tabs().stream().flatMap(tab -> Stream.<SheetOperation>concat(
                        tab.headers() == null ? Stream.empty() : Stream.of(new SetHeaderRow(tab.title(), tab.headers())),
                        tab.rows() == null ? Stream.empty() : Stream.of(new AppendRows(tab.title(), tab.rows()))))
                : Stream.of(operation)).toList();
    }

    private final class Run {

        private final String accessToken;
        private final String spreadsheetId;
        private final List<Map<String, Object>> pendingChanges = new ArrayList<>();
        private final List<WrittenRange> writes = new ArrayList<>();
        private List<Tab> tabs;
        private SheetTable table;
        private boolean inspectionRequested;

        private Run(String accessToken, String spreadsheetId) {
            this.accessToken = accessToken;
            this.spreadsheetId = spreadsheetId;
            this.tabs = reader.readTabs(accessToken, spreadsheetId);
        }

        private void perform(SheetOperation operation) {
            if (movesOrClearsCells(operation)) {
                writes.clear();
            }
            if (operation instanceof UpdateRecord update) {
                flush();
                records.locate(accessToken, spreadsheetId, tabs, update).forEach(cell ->
                        call(new SheetStep.Write(cell.range(), List.of(List.of(cell.value())), InputMode.RAW)));
                return;
            }
            for (SheetStep step : new OperationResolver(tabs).resolve(operation)) {
                if (step instanceof SheetStep.Structure structure) {
                    pendingChanges.add(structure.request());
                } else {
                    flush();
                    call(step);
                }
            }
            if (changesTabs(operation)) {
                flush();
                tabs = reader.readTabs(accessToken, spreadsheetId);
            }
        }

        private void call(SheetStep step) {
            if (step instanceof SheetStep.Write write) {
                sheets.writeValues(accessToken, spreadsheetId, write.range(), write.values(), write.mode());
                if (write.mode() == InputMode.RAW) {
                    writes.add(new WrittenRange(write.range(), write.values()));
                }
            } else if (step instanceof SheetStep.Append append) {
                sheets.appendValues(accessToken, spreadsheetId, append.range(), append.values());
            } else if (step instanceof SheetStep.Clear clear) {
                sheets.clearValues(accessToken, spreadsheetId, clear.range());
            } else if (step instanceof SheetStep.Read read) {
                table = SheetTable.ofRange(read.range(), sheets.readValues(accessToken, spreadsheetId, read.range()),
                        read.explicitRange());
            } else if (step instanceof SheetStep.Inspect) {
                inspectionRequested = true;
            }
        }

        private void flush() {
            List<Map<String, Object>> changes = List.copyOf(pendingChanges);
            pendingChanges.clear();
            sheets.batchUpdate(accessToken, spreadsheetId, changes);
        }

        private static boolean changesTabs(SheetOperation operation) {
            return operation instanceof SheetOperation.AddTab || operation instanceof SheetOperation.RenameTab
                    || operation instanceof SheetOperation.DeleteTab;
        }

        private static boolean movesOrClearsCells(SheetOperation operation) {
            return operation instanceof SheetOperation.ClearRange
                    || operation instanceof SheetOperation.InsertRows || operation instanceof SheetOperation.InsertColumns
                    || operation instanceof SheetOperation.DeleteRows || operation instanceof SheetOperation.DeleteColumns;
        }
    }
}
