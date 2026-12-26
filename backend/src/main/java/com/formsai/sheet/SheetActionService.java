package com.formsai.sheet;

import com.formsai.chat.ChatNotifier;
import com.formsai.chat.Message;
import com.formsai.chat.MessageView;
import com.formsai.common.AppClock;
import com.formsai.common.error.AppException;
import com.formsai.common.error.ErrorCode;
import com.formsai.common.error.GoogleAuthException;
import com.formsai.common.error.SheetsException;
import com.formsai.common.error.ValidationException;
import com.formsai.google.GoogleAccountService;
import com.formsai.sheet.GoogleSheetsClient.Snapshot;
import com.formsai.sheet.SheetAction.Kind;
import com.formsai.sheet.SheetActionRunner.Completion;
import com.formsai.sheet.operation.OperationDescriber;
import com.formsai.sheet.operation.SheetOperation;
import com.formsai.sheet.operation.SheetOperation.LinkExistingSpreadsheet;
import com.formsai.sheet.operation.SheetOperation.ReadRange;
import com.formsai.sheet.record.RecordResult;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SheetActionService {

    public record ExecutionResult(SheetActionView action, MessageView message) {
    }

    public record ReadAttempt(Status status, String text) {

        public enum Status { SUCCEEDED, ACCESS_NEEDED, ALREADY_RUNNING, FAILED }
    }

    private final SheetActionRepository actions;
    private final SheetActionRunner runner;
    private final SheetActionViews views;
    private final GoogleAccountService googleAccounts;
    private final SpreadsheetReader reader;
    private final ChatNotifier chat;
    private final TransactionTemplate transactions;
    private final AppClock clock;

    SheetActionService(SheetActionRepository actions, SheetActionRunner runner, SheetActionViews views,
                       GoogleAccountService googleAccounts, SpreadsheetReader reader, ChatNotifier chat,
                       TransactionTemplate transactions, AppClock clock) {
        this.actions = actions;
        this.runner = runner;
        this.views = views;
        this.googleAccounts = googleAccounts;
        this.reader = reader;
        this.chat = chat;
        this.transactions = transactions;
        this.clock = clock;
    }

    public SheetAction prepare(SheetSession session, Kind kind, String summary, List<SheetOperation> operations) {
        SheetAction action = draft(session, kind, summary, operations);
        actions.insert(action);
        return action;
    }

    public SheetAction prepareLink(SheetSession session, String spreadsheetId) {
        Snapshot found = preview(session.userId(), spreadsheetId);
        String title = found == null ? null : found.title();
        List<String> tabs = found == null ? List.of() : found.tabs().stream().map(Spreadsheet.Tab::title).toList();
        SheetAction action = SheetAction.prepare(session.userId(), session.conversationId(), null, Kind.LINK,
                title == null ? "Connect an existing Google Sheet." : "Connect “" + title + "”.",
                List.of(new LinkExistingSpreadsheet(spreadsheetId, title, tabs)), null, clock.now());
        actions.insert(action);
        return action;
    }

    public SheetAction saveAnswer(SheetSession session, RecordResult.Answer answer) {
        SheetAction action = draft(session, Kind.READ, answer.text(),
                List.of(new ReadRange(answer.tab(), answer.range(), null, null))).succeed(answer.table(), clock.now());
        actions.insert(action);
        return action;
    }

    public ReadAttempt readNow(SheetAction action) {
        SheetAction claimed;
        try {
            runner.requireSheetsAccess(action.userId());
            claimed = runner.claim(action).orElse(null);
        } catch (GoogleAuthException error) {
            return new ReadAttempt(ReadAttempt.Status.ACCESS_NEEDED, error.getMessage());
        }
        if (claimed == null) {
            return new ReadAttempt(ReadAttempt.Status.ALREADY_RUNNING, "");
        }
        try {
            Completion completion = runner.run(claimed);
            actions.update(completion.action());
            return new ReadAttempt(ReadAttempt.Status.SUCCEEDED, completion.describe());
        } catch (RuntimeException error) {
            SheetAction failed = runner.fail(claimed, error);
            return new ReadAttempt(error instanceof GoogleAuthException
                    ? ReadAttempt.Status.ACCESS_NEEDED : ReadAttempt.Status.FAILED, failed.error());
        }
    }

    public ExecutionResult execute(UUID userId, UUID actionId, boolean destructiveChangeConfirmed) {
        SheetAction action = actions.findOwned(actionId, userId).orElseThrow(() -> AppException.notFound("Google Sheets action"));
        if (action.isComplete()) {
            return new ExecutionResult(views.describe(action), null);
        }
        if (action.isDestructive() && !destructiveChangeConfirmed) {
            throw new AppException(ErrorCode.CONFIRMATION_REQUIRED,
                    "Confirm that you want to make this destructive change before Forms AI applies it.",
                    Map.of("action", views.describe(action)), null);
        }
        runner.requireSheetsAccess(userId);
        SheetAction claimed = runner.claim(action).orElseThrow(() ->
                new AppException(ErrorCode.CONFLICT, "This Google Sheets action is already running."));
        try {
            return complete(runner.run(claimed));
        } catch (RuntimeException error) {
            throw explainFailure(error, runner.fail(claimed, error));
        }
    }

    private ExecutionResult complete(Completion completion) {
        SheetAction action = completion.action();
        Message message = transactions.execute(status -> {
            actions.update(action);
            return chat.postSheetResult(action.conversationId(), completion.describe(), action.id());
        });
        SheetActionView view = views.describe(action, completion.spreadsheet());
        return new ExecutionResult(view, MessageView.of(message, view));
    }

    private RuntimeException explainFailure(RuntimeException error, SheetAction failed) {
        if (error instanceof GoogleAuthException) {
            return error;
        }
        Message message = chat.postSheetResult(failed.conversationId(), ActionWording.failure(failed.error()), null);
        Map<String, Object> details = Map.of("action", views.describe(failed), "message", MessageView.of(message, null));
        return error instanceof ValidationException
                ? new ValidationException(failed.error(), details, error)
                : new SheetsException(failed.error(), details, error);
    }

    private SheetAction draft(SheetSession session, Kind kind, String summary, List<SheetOperation> operations) {
        Spreadsheet spreadsheet = session.spreadsheet();
        return SheetAction.prepare(session.userId(), session.conversationId(),
                kind == Kind.CREATE || spreadsheet == null ? null : spreadsheet.id(), kind, summary, operations,
                OperationDescriber.describe(operations, spreadsheet == null ? List.of() : spreadsheet.tabs()), clock.now());
    }

    private Snapshot preview(UUID userId, String spreadsheetId) {
        try {
            runner.requireSheetsAccess(userId);
            return reader.open(googleAccounts.accessTokenFor(userId), spreadsheetId);
        } catch (GoogleAuthException error) {
            return null;
        }
    }
}
