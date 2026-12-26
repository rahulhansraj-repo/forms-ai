package com.formsai.common;

import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class AppClock {

    private long lastIssued;

    public synchronized Instant now() {
        lastIssued = Math.max(System.currentTimeMillis(), lastIssued + 1);
        return Instant.ofEpochMilli(lastIssued);
    }
}
