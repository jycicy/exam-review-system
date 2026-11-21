package com.examreview.reviewalg;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

public final class AnswerGrader {
    private AnswerGrader() {}

    public static boolean same(String questionType, String standard, String submitted) {
        if (standard == null || standard.isBlank()) {
            throw new BizException(ErrorCode.NEED_ANSWER);
        }
        return normalize(questionType, standard).equals(normalize(questionType, submitted));
    }

    public static String normalize(String questionType, String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim().toUpperCase(Locale.ROOT).replace('，', ',');
        if ("JUDGE".equals(questionType)) {
            return switch (value) {
                case "对", "正确", "TRUE", "T", "Y", "YES" -> "T";
                case "错", "错误", "FALSE", "F", "N", "NO" -> "F";
                default -> value;
            };
        }
        if ("MULTIPLE".equals(questionType)) {
            return Arrays.stream(value.split(","))
                    .map(String::trim)
                    .filter(part -> !part.isEmpty())
                    .distinct()
                    .sorted()
                    .collect(Collectors.joining(","));
        }
        return value;
    }
}
