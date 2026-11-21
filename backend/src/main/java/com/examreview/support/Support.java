package com.examreview.support;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.examreview.reviewalg.OptionChecks;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

@Component
public class Support {
    private final ObjectMapper objectMapper;

    public Support(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public static long id(String raw) {
        try {
            if (raw == null || !raw.matches("\\d{1,20}")) {
                throw new NumberFormatException();
            }
            return Long.parseLong(raw);
        } catch (NumberFormatException ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "编号不正确");
        }
    }

    public static String sid(Long id) {
        return id == null ? null : Long.toString(id);
    }

    public static void username(String raw) {
        if (raw == null || !raw.matches("[A-Za-z0-9_]{3,32}")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名需要 3 到 32 位字母、数字或下划线");
        }
    }

    public static void password(String raw) {
        if (raw == null || raw.length() < 8 || raw.length() > 64
                || raw.chars().noneMatch(Character::isLetter)
                || raw.chars().noneMatch(Character::isDigit)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "口令至少 8 位，并同时包含字母和数字");
        }
    }

    public static String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static String sha256(byte[] raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest request = attrs.getRequest();
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
            return request.getRemoteAddr();
        }
        return null;
    }

    public static String clip(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    public String optionsJson(List<OptionChecks.OptionItem> options) {
        try {
            return objectMapper.writeValueAsString(options);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "选项格式不正确");
        }
    }

    public List<OptionChecks.OptionItem> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<OptionChecks.OptionItem>>() {});
        } catch (Exception ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "选项格式不正确");
        }
    }

    public static String imageMime(byte[] data) {
        if (data.length >= 3 && (data[0] & 0xff) == 0xff && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff) {
            return "image/jpeg";
        }
        if (data.length >= 8 && (data[0] & 0xff) == 0x89 && data[1] == 0x50 && data[2] == 0x4e && data[3] == 0x47) {
            return "image/png";
        }
        if (data.length >= 12 && data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
