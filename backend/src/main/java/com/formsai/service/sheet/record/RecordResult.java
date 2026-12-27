package com.formsai.service.sheet.record;

import com.formsai.model.sheet.SheetOperation.UpdateRecord;
import com.formsai.model.sheet.SheetTable;

public sealed interface RecordResult {

    record Reply(String text, boolean needsClarification) implements RecordResult {
    }

    record Update(UpdateRecord operation, String note) implements RecordResult {
    }

    record Answer(String text, String tab, String range, SheetTable table) implements RecordResult {
    }

    static Reply clarify(String text) {
        return new Reply(text, true);
    }
}
