package com.formsai.sheet.operation;

import java.util.List;
import java.util.Map;

public sealed interface SheetStep {

    enum InputMode { RAW, USER_ENTERED }

    record Structure(Map<String, Object> request) implements SheetStep {
    }

    record Write(String range, List<List<String>> values, InputMode mode) implements SheetStep {
    }

    record Append(String range, List<List<String>> values) implements SheetStep {
    }

    record Clear(String range) implements SheetStep {
    }

    record Read(String range, boolean explicitRange) implements SheetStep {
    }

    record Inspect() implements SheetStep {
    }
}
