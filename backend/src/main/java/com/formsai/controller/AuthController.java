package com.formsai.controller;

import com.formsai.dto.request.ChangePasswordRequest;
import com.formsai.dto.request.LogInRequest;
import com.formsai.dto.request.SignUpRequest;
import com.formsai.dto.request.UpdateProfileRequest;
import com.formsai.dto.response.UserResponse;
import com.formsai.model.auth.User;
import com.formsai.security.CurrentUser;
import com.formsai.security.RateLimited;
import com.formsai.security.RateLimited.Policy;
import com.formsai.security.SessionCookie;
import com.formsai.service.auth.AuthService;
import com.formsai.service.auth.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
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
