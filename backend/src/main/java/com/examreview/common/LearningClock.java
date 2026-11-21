package com.examreview.common;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class LearningClock {
    private LearningClock() {}

    public static ZoneId zone(String timezone) {
        try {
            return ZoneId.of(timezone == null || timezone.isBlank() ? "Asia/Shanghai" : timezone);
        } catch (DateTimeException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "时区无效");
        }
    }

    public static LocalDate today(String timezone, Instant instant) {
        return LocalDate.ofInstant(instant, zone(timezone));
    }
}
