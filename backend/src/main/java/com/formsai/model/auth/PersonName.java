package com.formsai.model.auth;

import com.formsai.exception.ValidationException;
import com.formsai.util.Text;
import java.util.regex.Pattern;

public record PersonName(String firstName, String lastName) {

    private static final int MAX_LENGTH = 100;
    private static final Pattern SPACES = Text.pattern("\\s+");

    public static PersonName parse(String firstName, String lastName) {
        return new PersonName(normalize(firstName, "firstName", "First name"), normalize(lastName, "lastName", "Last name"));
    }

    private static String normalize(String raw, String field, String label) {
        String normalized = SPACES.matcher(Text.trim(raw)).replaceAll(" ");
        if (normalized.isEmpty()) {
            throw ValidationException.forField(field, label + " is required.");
        }
        if (normalized.length() > MAX_LENGTH) {
            throw ValidationException.forField(field, label + " must be at most " + MAX_LENGTH + " characters.");
        }
        return normalized;
    }
}
