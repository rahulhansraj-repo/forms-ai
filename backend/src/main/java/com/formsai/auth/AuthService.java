package com.formsai.auth;

import com.formsai.auth.AuthController.ChangePasswordRequest;
import com.formsai.auth.AuthController.LogInRequest;
import com.formsai.auth.AuthController.SignUpRequest;
import com.formsai.auth.AuthController.UpdateProfileRequest;
import com.formsai.common.AppClock;
import com.formsai.common.error.AppException;
import com.formsai.common.error.ErrorCode;
import com.formsai.common.error.ValidationException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final SessionService sessions;
    private final AppClock clock;
    private final String decoyHash;

    public AuthService(UserRepository users, PasswordHasher hasher, SessionService sessions, AppClock clock) {
        this.users = users;
        this.hasher = hasher;
        this.sessions = sessions;
        this.clock = clock;
        this.decoyHash = hasher.hash("forms-ai-decoy-password");
    }

    public User signUp(SignUpRequest request) {
        PersonName name = PersonName.parse(request.firstName(), request.lastName());
        String email = CredentialRules.normalizeEmail(request.email());
        CredentialRules.requireAcceptablePassword(request.password(), request.confirmPassword(), "password");
        User user = User.register(name, email, hasher.hash(request.password()), clock.now());
        users.insert(user);
        return user;
    }

    public User logIn(LogInRequest request) {
        Optional<User> user = findByEmail(request.email());
        boolean matches = hasher.verify(request.password(), user.map(User::passwordHash).orElse(decoyHash));
        return user.filter(found -> matches).orElseThrow(() ->
                new AppException(ErrorCode.INVALID_CREDENTIALS, "Email or password is incorrect."));
    }

    public User requireUser(UUID userId) {
        return users.findById(userId).orElseThrow(AppException::unauthenticated);
    }

    public User updateProfile(UUID userId, UpdateProfileRequest request) {
        User renamed = requireUser(userId).rename(PersonName.parse(request.firstName(), request.lastName()), clock.now());
        users.update(renamed);
        return renamed;
    }

    public void changePassword(CurrentUser currentUser, ChangePasswordRequest request) {
        User user = requireUser(currentUser.id());
        if (!hasher.verify(request.currentPassword(), user.passwordHash())) {
            throw ValidationException.forField("currentPassword", "Current password is incorrect.");
        }
        CredentialRules.requireAcceptablePassword(request.newPassword(), request.confirmPassword(), "newPassword");
        users.update(user.withPasswordHash(hasher.hash(request.newPassword()), clock.now()));
        sessions.endOtherSessions(currentUser);
    }

    private Optional<User> findByEmail(String email) {
        try {
            return users.findByEmail(CredentialRules.normalizeEmail(email));
        } catch (ValidationException invalidEmail) {
            return Optional.empty();
        }
    }
}
