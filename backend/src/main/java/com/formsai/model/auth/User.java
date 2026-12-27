package com.formsai.model.auth;

import java.time.Instant;
import java.util.UUID;

public record User(UUID id, String firstName, String lastName, String email, String passwordHash,
                   Instant createdAt, Instant updatedAt) {

    public static User register(PersonName name, String email, String passwordHash, Instant at) {
        return new User(UUID.randomUUID(), name.firstName(), name.lastName(), email, passwordHash, at, at);
    }

    public User rename(PersonName name, Instant at) {
        return new User(id, name.firstName(), name.lastName(), email, passwordHash, createdAt, at);
    }

    public User withPasswordHash(String newPasswordHash, Instant at) {
        return new User(id, firstName, lastName, email, newPasswordHash, createdAt, at);
    }
}
