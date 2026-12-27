package com.formsai.dto.response;

import com.formsai.model.google.GoogleAccount;
import java.time.Instant;

public record GoogleConnectionView(boolean connected, String email, Instant connectedAt, Capabilities capabilities) {

    public record Capabilities(boolean forms, boolean sheets) {
    }

    public static final GoogleConnectionView DISCONNECTED =
            new GoogleConnectionView(false, null, null, new Capabilities(false, false));

    public static GoogleConnectionView of(GoogleAccount account) {
        return new GoogleConnectionView(true, account.email(), account.createdAt(),
                new Capabilities(account.canManageForms(), account.canManageSheets()));
    }
}
