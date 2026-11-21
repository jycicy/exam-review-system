package com.examreview.common;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public final class Utc {
    private Utc() {}

    public static LocalDateTime now() {
        Instant instant = Instant.now();
        long millis = instant.toEpochMilli();
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC);
    }

    public static String text(LocalDateTime value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC).toString();
    }
}
