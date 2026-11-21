package com.examreview.support;

import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.config.AppProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class FileStore {
    private final Path root;

    public FileStore(AppProperties properties) throws IOException {
        this.root = Path.of(properties.storageDir()).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    public String save(long userId, byte[] bytes, String extension) {
        try {
            Path dir = root.resolve(Long.toString(userId)).normalize();
            if (!dir.startsWith(root)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "存储路径无效");
            }
            Files.createDirectories(dir);
            Path target = dir.resolve(UUID.randomUUID() + extension).normalize();
            if (!target.startsWith(root)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "存储路径无效");
            }
            Files.write(target, bytes);
            return target.toString();
        } catch (IOException ex) {
            throw new BizException(ErrorCode.INTERNAL, "文件保存失败");
        }
    }

    public byte[] read(String stored) {
        try {
            Path target = Path.of(stored).toAbsolutePath().normalize();
            if (!target.startsWith(root) || !Files.isRegularFile(target)) {
                throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
            }
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new BizException(ErrorCode.NOT_FOUND, "附件不存在");
        }
    }

    public String readText(String stored) {
        byte[] bytes = read(stored);
        for (byte value : bytes) {
            if (value == 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "文档必须是文本");
            }
        }
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    public void deleteQuietly(String stored) {
        if (stored == null || stored.isBlank()) {
            return;
        }
        try {
            Path target = Path.of(stored).toAbsolutePath().normalize();
            if (target.startsWith(root)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // 删除失败留给下次任务重试时再处理文件
        }
    }
}
