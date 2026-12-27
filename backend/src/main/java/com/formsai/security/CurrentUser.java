package com.formsai.security;

import java.util.UUID;

public record CurrentUser(UUID id, UUID sessionId) {

    static final String REQUEST_ATTRIBUTE = CurrentUser.class.getName();
}
