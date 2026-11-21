package com.examreview.config;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.EnumSet;
import java.util.Set;

@Component
public class StartupTasks implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(StartupTasks.class);
    private final AppProperties properties;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public StartupTasks(AppProperties properties, UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (properties.jwt().secret() == null || properties.jwt().secret().length() < 32) {
            throw new IllegalStateException("JWT_SECRET 至少需要 32 个字符");
        }
        if ("mysql".equalsIgnoreCase(properties.dbType()) && (System.getenv("DB_PASSWORD") == null || System.getenv("DB_PASSWORD").isBlank())
                && (propertiesFromBlankPassword())) {
            throw new IllegalStateException("DB_PASSWORD 不能为空");
        }
        Long admins = userMapper.selectCount(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getRole, "ADMIN"));
        if (admins != null && admins > 0) {
            return;
        }
        String username = properties.admin().username() == null || properties.admin().username().isBlank() ? "admin" : properties.admin().username();
        if (userMapper.selectCount(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getUsername, username)) > 0) {
            throw new IllegalStateException("初始管理员用户名已被占用");
        }
        String password = properties.admin().password();
        boolean generated = password == null || password.isBlank();
        if (generated) {
            password = randomPassword();
            Path file = Path.of("data", "initial-admin-password.txt");
            Files.createDirectories(file.getParent());
            Files.writeString(file, password + System.lineSeparator());
            try {
                Files.setPosixFilePermissions(file, EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
                file.toFile().setReadable(false, false);
                file.toFile().setReadable(true, true);
                file.toFile().setWritable(true, true);
            }
            log.info("initial admin password written to data/initial-admin-password.txt; password is not logged");
        }
        UserAccount admin = new UserAccount();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole("ADMIN");
        admin.setTimezone("Asia/Shanghai");
        admin.setSceneId(2L);
        admin.setStatus("ACTIVE");
        admin.setMustChangePassword(1);
        userMapper.insert(admin);
        log.info("created initial admin username={}", username);
    }

    private boolean propertiesFromBlankPassword() {
        String password = System.getenv().getOrDefault("DB_PASSWORD", "");
        return password.isBlank();
    }

    private String randomPassword() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 18; i++) {
            builder.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return builder.append("a7").toString();
    }
}
