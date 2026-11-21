package com.examreview.reviewalg;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class OptionChecks {
    private OptionChecks() {}

    public record OptionItem(String key, String text) {}

    public static List<OptionItem> normalize(String questionType, List<OptionItem> options, String answer) {
        if (questionType == null || !Set.of("SINGLE", "MULTIPLE", "JUDGE").contains(questionType)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "题型只支持单选、多选和判断");
        }
        List<OptionItem> normalized;
        if ("JUDGE".equals(questionType)) {
            normalized = List.of(new OptionItem("T", "正确"), new OptionItem("F", "错误"));
        } else {
            if (options == null || options.size() < 2 || options.size() > 6) {
                throw new BizException(ErrorCode.BAD_REQUEST, "客观题需要 2 到 6 个选项");
            }
            Set<String> keys = new HashSet<>();
            normalized = options.stream().map(item -> {
                String key = item.key() == null ? "" : item.key().trim().toUpperCase(Locale.ROOT);
                String text = item.text() == null ? "" : item.text().trim();
                if (!key.matches("[A-F]") || text.isEmpty() || text.length() > 500) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "选项键必须是 A-F，内容不能为空");
                }
                if (!keys.add(key)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "选项键重复");
                }
                return new OptionItem(key, text);
            }).toList();
        }
        if (answer != null && !answer.isBlank()) {
            String normalizedAnswer = AnswerGrader.normalize(questionType, answer);
            Set<String> keys = new HashSet<>();
            normalized.forEach(item -> keys.add(item.key()));
            if ("MULTIPLE".equals(questionType)) {
                if (normalizedAnswer.isBlank() || ArraysMissing(normalizedAnswer, keys)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "多选答案必须是选项键");
                }
            } else if (!keys.contains(normalizedAnswer)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "答案必须是选项键");
            }
        }
        return normalized;
    }

    private static boolean ArraysMissing(String answer, Set<String> keys) {
        for (String part : answer.split(",")) {
            if (!keys.contains(part)) {
                return true;
            }
        }
        return false;
    }
}
