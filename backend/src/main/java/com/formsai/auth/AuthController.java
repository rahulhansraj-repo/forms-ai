package com.formsai.auth;

import com.formsai.config.RateLimited;
import com.formsai.config.RateLimited.Policy;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    public record SignUpRequest(
            @NotNull @Size(max = 200) String firstName,
            @NotNull @Size(max = 200) String lastName,
            @NotNull @Size(max = 320) String email,
            @NotNull @Size(max = 256) String password,
            @NotNull @Size(max = 256) String confirmPassword) {
    }

    public record LogInRequest(@NotNull @Size(max = 320) String email, @NotNull @Size(max = 256) String password) {
    }

    public record UpdateProfileRequest(@NotNull @Size(max = 200) String firstName, @NotNull @Size(max = 200) String lastName) {
    }

    public record ChangePasswordRequest(
            @NotNull @Size(max = 256) String currentPassword,
            @NotNull @Size(max = 256) String newPassword,
            @NotNull @Size(max = 256) String confirmPassword) {
    }

    public record UserResponse(UserView user) {

        static UserResponse of(User user) {
            return new UserResponse(
                    new UserView(user.id(), user.firstName(), user.lastName(), user.email(), user.createdAt()));
        }
    }

    public record UserView(UUID id, String firstName, String lastName, String email, Instant createdAt) {
    }

    private final AuthService auth;
    private final SessionService sessions;
    private final SessionCookie sessionCookie;

    public AuthController(AuthService auth, SessionService sessions, SessionCookie sessionCookie) {
        this.auth = auth;
        this.sessions = sessions;
        this.sessionCookie = sessionCookie;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    @RateLimited(Policy.AUTHENTICATION)
    public UserResponse signUp(@Valid @RequestBody SignUpRequest request, HttpServletResponse response) {
        return startSession(auth.signUp(request), response);
    }

    @PostMapping("/login")
    @RateLimited(Policy.AUTHENTICATION)
    public UserResponse logIn(@Valid @RequestBody LogInRequest request, HttpServletResponse response) {
        return startSession(auth.logIn(request), response);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logOut(HttpServletRequest request, HttpServletResponse response) {
        String token = sessionCookie.read(request);
        if (token != null) {
            sessions.end(token);
        }
        sessionCookie.clear(response);
    }

    @GetMapping("/me")
    public UserResponse currentUser(CurrentUser user) {
        return UserResponse.of(auth.requireUser(user.id()));
    }

    @PatchMapping("/me")
    public UserResponse updateProfile(CurrentUser user, @Valid @RequestBody UpdateProfileRequest request) {
        return UserResponse.of(auth.updateProfile(user.id(), request));
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RateLimited(Policy.AUTHENTICATION)
    public void changePassword(CurrentUser user, @Valid @RequestBody ChangePasswordRequest request) {
        auth.changePassword(user, request);
    }

    private UserResponse startSession(User user, HttpServletResponse response) {
        sessionCookie.write(response, sessions.start(user.id()));
        return UserResponse.of(user);
    }
}
