package com.formsai.service.sheet;

import com.formsai.exception.AppException;
import com.formsai.exception.ErrorCode;
import com.formsai.exception.GoogleAuthException;
import com.formsai.model.sheet.SheetAction;
import com.formsai.model.sheet.Spreadsheet;
import com.formsai.repository.SheetActionRepository;
import com.formsai.service.google.GoogleAccountService;
import com.formsai.util.AppClock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class SheetActionRunner {

    private static final Logger log = LoggerFactory.getLogger(SheetActionRunner.class);
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(5);

    record Completion(SheetAction action, Spreadsheet spreadsheet, String summary) {

        String describe() {
            return ActionWording.success(action, spreadsheet, summary);
        }
    }

    private final GoogleAccountService googleAccounts;
    private final SheetActionRepository actions;
    private final SheetActionExecutor executor;
    private final SheetAssistant assistant;
    private final AppClock clock;

    SheetActionRunner(GoogleAccountService googleAccounts, SheetActionRepository actions, SheetActionExecutor executor,
                      SheetAssistant assistant, AppClock clock) {
        this.googleAccounts = googleAccounts;
        this.actions = actions;
        this.executor = executor;
        this.assistant = assistant;
        this.clock = clock;
    }

    void requireSheetsAccess(UUID userId) {
        if (!googleAccounts.requireConnected(userId).canManageSheets()) {
            throw new GoogleAuthException(ErrorCode.GOOGLE_SHEETS_ACCESS_REQUIRED,
                    "Allow Forms AI to use Google Sheets, then try again.");
        }
    }

    Optional<SheetAction> claim(SheetAction action) {
        Instant now = clock.now();
        return actions.claim(action, now, now.minus(ABANDONED_AFTER));
    }

    Completion run(SheetAction claimed) {
        String accessToken = googleAccounts.accessTokenFor(claimed.userId());
        SheetActionExecutor.Outcome outcome = executor.execute(accessToken, claimed);
        String summary = outcome.table() != null && outcome.action().wantsSummary()
                ? assistant.summarize(outcome.action().summary(), outcome.spreadsheet().title(), outcome.table()) : null;
        return new Completion(outcome.action().succeed(outcome.table(), clock.now()), outcome.spreadsheet(), summary);
    }

    SheetAction fail(SheetAction claimed, RuntimeException error) {
        log.warn("Google Sheets action {} failed", claimed.id(), error);
        String reason = error instanceof AppException ? error.getMessage() : "Something went wrong while talking to Google Sheets.";
        SheetAction failed = actions.findOwned(claimed.id(), claimed.userId()).orElse(claimed).fail(reason, clock.now());
        actions.update(failed);
        return failed;
    }
}
