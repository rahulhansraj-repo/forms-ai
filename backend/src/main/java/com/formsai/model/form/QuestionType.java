package com.formsai.model.form;

public enum QuestionType {
    SHORT_ANSWER("Short answer"),
    PARAGRAPH("Paragraph"),
    EMAIL("Email"),
    MULTIPLE_CHOICE("Multiple choice"),
    CHECKBOXES("Checkboxes"),
    DROPDOWN("Dropdown"),
    LINEAR_SCALE("Linear scale"),
    DATE("Date"),
    TIME("Time");

    private final String label;

    QuestionType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isChoice() {
        return this == MULTIPLE_CHOICE || this == CHECKBOXES || this == DROPDOWN;
    }
}
