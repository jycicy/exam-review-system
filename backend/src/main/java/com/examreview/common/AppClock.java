package com.examreview.common;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class AppClock {
    private final AtomicReference<Instant> override = new AtomicReference<>();

    public Instant instant() {
        Instant fixed = override.get();
        return fixed == null ? Instant.now() : fixed;
    }

    public void setForTest(Instant instant) {
        override.set(instant);
    }

    public void clearForTest() {
        override.set(null);
    }
}
