package com.formsai.service.auth;

import com.formsai.exception.ValidationException;
import com.formsai.util.Text;
import java.util.regex.Pattern;

final class CredentialRules {

    private static final int EMAIL_MAX_LENGTH = 254;
    private static final int PASSWORD_MIN_LENGTH = 8;
    private static final int PASSWORD_MAX_LENGTH = 128;
    private static final Pattern EMAIL = Text.exactPattern("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private CredentialRules() {
    }

    static String normalizeEmail(String raw) {
        String email = Text.lower(Text.trim(raw));
        if (email.length() > EMAIL_MAX_LENGTH || !Text.found(EMAIL, email)) {
            throw ValidationException.forField("email", "Enter a valid email address.");
        }
        return email;
    }

    static void requireAcceptablePassword(String password, String confirmation, String field) {
        if (password.length() < PASSWORD_MIN_LENGTH) {
            throw ValidationException.forField(field, "Password must be at least " + PASSWORD_MIN_LENGTH + " characters.");
        }
        if (password.length() > PASSWORD_MAX_LENGTH) {
            throw ValidationException.forField(field, "Password must be at most " + PASSWORD_MAX_LENGTH + " characters.");
        }
        if (!Text.found(LETTER, password) || !Text.found(DIGIT, password)) {
            throw ValidationException.forField(field, "Password must contain at least one letter and one number.");
        }
        if (!password.equals(confirmation)) {
            throw ValidationException.forField("confirmPassword", "Passwords do not match.");
        }
    }
}
