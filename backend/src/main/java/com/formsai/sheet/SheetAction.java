package com.formsai.sheet;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.formsai.sheet.operation.SheetOperation;
import com.formsai.sheet.operation.SheetOperation.CreateSpreadsheet;
import com.formsai.sheet.operation.SheetOperation.LinkExistingSpreadsheet;
import com.formsai.sheet.operation.SheetOperation.ReadRange;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record SheetAction(UUID id, UUID userId, UUID conversationId, UUID spreadsheetId, Kind kind, String summary,
                          List<SheetOperation> operations, Status status, Result result, String error, List<Step> steps,
                          Instant createdAt, Instant updatedAt) {

    public enum Kind { CREATE, MODIFY, READ, LINK }

    public enum Status { PENDING, RUNNING, SUCCEEDED, FAILED }

    public record Result(SheetTable table) {
    }

    public record Step(String text, String done, Change change, @JsonInclude(JsonInclude.Include.NON_NULL) String note) {
    }

    public record Change(String from, String to) {
    }

    public static SheetAction prepare(UUID userId, UUID conversationId, UUID spreadsheetId, Kind kind, String summary,
                                      List<SheetOperation> operations, List<Step> steps, Instant at) {
        return new SheetAction(UUID.randomUUID(), userId, conversationId, spreadsheetId, kind, summary, operations,
                Status.PENDING, null, null, steps, at, at);
    }

    public boolean isDestructive() {
        return operations.stream().anyMatch(SheetOperation::removesData);
    }

    boolean isComplete() {
        return status == Status.SUCCEEDED;
    }

    public String plannedTitle() {
        return find(CreateSpreadsheet.class).map(CreateSpreadsheet::title)
                .or(() -> linkTarget().map(LinkExistingSpreadsheet::title)).orElse(null);
    }

    Optional<LinkExistingSpreadsheet> linkTarget() {
        return find(LinkExistingSpreadsheet.class);
    }

    boolean wantsSummary() {
        return operations.stream().anyMatch(operation -> operation instanceof ReadRange read && Boolean.TRUE.equals(read.summarize()));
    }

    <T extends SheetOperation> Optional<T> find(Class<T> type) {
        return operations.stream().filter(type::isInstance).map(type::cast).findFirst();
    }

    SheetAction attachSpreadsheet(UUID newSpreadsheetId, Instant at) {
        return new SheetAction(id, userId, conversationId, newSpreadsheetId, kind, summary, operations, status, result,
                error, steps, createdAt, at);
    }

    public SheetAction succeed(SheetTable table, Instant at) {
        return new SheetAction(id, userId, conversationId, spreadsheetId, kind, summary, operations, Status.SUCCEEDED,
                new Result(table), null, steps, createdAt, at);
    }

    SheetAction fail(String reason, Instant at) {
        return new SheetAction(id, userId, conversationId, spreadsheetId, kind, summary, operations, Status.FAILED, result,
                reason, steps, createdAt, at);
    }

    SheetTable table() {
        return result == null ? null : result.table();
    }
}
