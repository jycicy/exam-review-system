package com.examreview.reviewalg;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * SR_RULE_V1。受 SM-2 启发，间隔和简易度都用提交前的旧值计算。简易度以千分整数保存。
 */
public final class ReviewAlgorithm {
    public static final int INITIAL_E = 2500;
    public static final int MIN_E = 1300;
    public static final int MAX_E = 3000;

    private ReviewAlgorithm() {}

    public record State(int easeMilli, int successes, int intervalDays, int lapses) {}

    public record Outcome(State state, int quality, boolean archive) {}

    public static int selfQuality(String rating) {
        if (rating == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择自评：不会、困难、记得或很容易");
        }
        return switch (rating.trim().toUpperCase()) {
            case "0", "AGAIN" -> 1;
            case "1", "HARD" -> 3;
            case "2", "GOOD" -> 4;
            case "3", "EASY" -> 5;
            default -> throw new BizException(ErrorCode.BAD_REQUEST, "自评只能是 0/1/2/3，或不会、困难、记得、很容易");
        };
    }

    public static int resolveQuality(String mode, Boolean objectiveCorrect, String selfRating, boolean hintUsed) {
        int quality;
        if ("OBJECTIVE".equals(mode) || "AUTO".equals(mode)) {
            if (objectiveCorrect == null) {
                throw new BizException(ErrorCode.NEED_ANSWER);
            }
            quality = objectiveCorrect ? selfQuality(selfRating) : 1;
        } else if ("SELF".equals(mode)) {
            quality = selfQuality(selfRating);
        } else {
            throw new BizException(ErrorCode.BAD_REQUEST, "复习方式只能是客观判分或自评");
        }
        if (hintUsed) {
            quality = Math.min(quality, 2);
        }
        return quality;
    }

    public static Outcome step(State state, int quality) {
        int oldInterval = state.intervalDays();
        int oldEase = state.easeMilli();
        int nextSuccesses;
        int nextInterval;
        int nextEase;
        int nextLapses;
        if (quality < 3) {
            nextSuccesses = 0;
            nextInterval = 1;
            nextEase = Math.max(MIN_E, oldEase - 200);
            nextLapses = state.lapses() + 1;
        } else if (quality == 3) {
            nextSuccesses = 0;
            nextInterval = Math.max(1, Math.min(7, oldInterval / 2));
            nextEase = Math.max(MIN_E, oldEase - 150);
            nextLapses = state.lapses();
        } else {
            nextSuccesses = state.successes() + 1;
            if (nextSuccesses == 1) {
                nextInterval = 1;
            } else if (nextSuccesses == 2) {
                nextInterval = 3;
            } else {
                nextInterval = Math.max(1, Math.min(30, (oldInterval * oldEase + 500) / 1000));
            }
            nextEase = Math.min(MAX_E, oldEase + (quality == 5 ? 100 : 0));
            nextLapses = state.lapses();
        }
        boolean archive = quality >= 4 && nextSuccesses >= 5 && nextInterval >= 21;
        return new Outcome(new State(nextEase, nextSuccesses, nextInterval, nextLapses), quality, archive);
    }

    public static Instant dueInstant(Instant submittedAt, ZoneId zone, int intervalDays) {
        LocalDate studyDate = LocalDate.ofInstant(submittedAt, zone);
        return studyDate.plusDays(intervalDays).atStartOfDay(zone).toInstant();
    }

    public static Instant nextLocalMidnight(Instant now, ZoneId zone) {
        LocalDate today = LocalDate.ofInstant(now, zone);
        return today.plusDays(1).atStartOfDay(zone).toInstant();
    }

    public static boolean isDue(Instant dueAt, Instant now, ZoneId zone) {
        return dueAt != null && dueAt.isBefore(nextLocalMidnight(now, zone));
    }

    public static LocalDate studyDate(Instant now, ZoneId zone) {
        return LocalDate.ofInstant(now, zone);
    }

    public static ZonedDateTime zoned(Instant instant, ZoneId zone) {
        return instant.atZone(zone);
    }
}
