package com.formsai.dto.response;

import com.formsai.model.auth.User;

public record UserResponse(UserView user) {

    public static UserResponse of(User user) {
        return new UserResponse(
                new UserView(user.id(), user.firstName(), user.lastName(), user.email(), user.createdAt()));
    }
}
