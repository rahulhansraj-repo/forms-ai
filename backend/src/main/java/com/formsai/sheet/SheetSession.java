package com.formsai.sheet;

import com.formsai.sheet.record.RecordMemory;
import java.util.UUID;

public record SheetSession(UUID userId, UUID conversationId, Spreadsheet spreadsheet, RecordMemory memory) {

    public boolean hasSpreadsheet() {
        return spreadsheet != null;
    }
}
