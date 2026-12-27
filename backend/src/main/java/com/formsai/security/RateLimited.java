package com.formsai.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.Duration;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimited {

    Policy value();

    enum Policy {
        AUTHENTICATION(30, Duration.ofMinutes(15), "Too many sign-in attempts. Please wait a few minutes."),
        CHAT(30, Duration.ofMinutes(1), "You are sending messages too quickly. Please slow down."),
        PUBLISHING(10, Duration.ofMinutes(1), "Too many publish attempts. Please wait a moment."),
        SHEETS(20, Duration.ofMinutes(1), "Too many Google Sheets actions. Please wait a moment.");

        final int limit;
        final Duration window;
        final String message;

        Policy(int limit, Duration window, String message) {
            this.limit = limit;
            this.window = window;
            this.message = message;
        }
    }
}
