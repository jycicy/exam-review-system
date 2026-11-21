package com.examreview.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.examreview.api.ApiViews.TokenView;
import com.examreview.api.ApiViews.UserView;
import com.examreview.common.BizException;
import com.examreview.common.ErrorCode;
import com.examreview.common.LearningClock;
import com.examreview.common.Utc;
import com.examreview.config.AppProperties;
import com.examreview.entity.RefreshToken;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.RefreshTokenMapper;
import com.examreview.mapper.UserMapper;
import com.examreview.redisx.DenylistService;
import com.examreview.security.JwtService;
import com.examreview.support.Support;
import io.jsonwebtoken.Claims;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private final UserMapper userMapper;
    private final RefreshTokenMapper refreshTokenMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final DenylistService denylistService;
    private final AuditService auditService;
    private final AppProperties properties;

    public AuthService(UserMapper userMapper, RefreshTokenMapper refreshTokenMapper, PasswordEncoder passwordEncoder,
                       JwtService jwtService, DenylistService denylistService, AuditService auditService, AppProperties properties) {
        this.userMapper = userMapper;
        this.refreshTokenMapper = refreshTokenMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.denylistService = denylistService;
        this.auditService = auditService;
        this.properties = properties;
    }

    @Transactional
    public TokenView register(String username, String password, String timezone) {
        Support.username(username);
        Support.password(password);
        if (timezone != null && !timezone.isBlank()) {
            LearningClock.zone(timezone);
        }
        Long exists = userMapper.selectCount(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "用户名已存在");
        }
        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole("STUDENT");
        user.setTimezone(timezone == null || timezone.isBlank() ? "Asia/Shanghai" : timezone);
        user.setSceneId(2L);
        user.setStatus("ACTIVE");
        user.setMustChangePassword(0);
        userMapper.insert(user);
        auditService.record(user.getId(), "REGISTER", "USER", user.getId(), "student");
        return issue(user);
    }

    public TokenView login(String username, String password) {
        UserAccount user = userMapper.selectOne(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getUsername, username));
        if (user == null || !"ACTIVE".equals(user.getStatus()) || !passwordEncoder.matches(password, user.getPasswordHash())) {
            auditService.record(user == null ? null : user.getId(), "LOGIN_FAIL", "USER", user == null ? null : user.getId(), "rejected");
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        auditService.record(user.getId(), "LOGIN", "USER", user.getId(), "ok");
        return issue(user);
    }

    @Transactional
    public TokenView refresh(String refreshToken) {
        RefreshToken stored = findRefresh(refreshToken);
        if (stored.getRevokedAt() != null || stored.getExpiresAt().isBefore(Utc.now())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录已失效");
        }
        stored.setRevokedAt(Utc.now());
        refreshTokenMapper.updateById(stored);
        UserAccount user = userMapper.selectById(stored.getUserId());
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不可用");
        }
        return issue(user);
    }

    @Transactional
    public void logout(String accessToken, String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            RefreshToken stored = refreshTokenMapper.selectOne(Wrappers.<RefreshToken>lambdaQuery()
                    .eq(RefreshToken::getTokenHash, Support.sha256(refreshToken)));
            if (stored != null && stored.getRevokedAt() == null) {
                stored.setRevokedAt(Utc.now());
                refreshTokenMapper.updateById(stored);
            }
        }
        if (accessToken != null && accessToken.startsWith("Bearer ")) {
            accessToken = accessToken.substring(7).trim();
        }
        if (accessToken != null && !accessToken.isBlank()) {
            jwtService.parse(accessToken).ifPresent(claims -> {
                if ("access".equals(claims.get("typ")) && claims.getId() != null && claims.getExpiration() != null) {
                    LocalDateTime exp = LocalDateTime.ofInstant(claims.getExpiration().toInstant(), java.time.ZoneOffset.UTC);
                    denylistService.deny(claims.getId(), exp);
                }
            });
        }
    }

    @Transactional
    public TokenView changePassword(long userId, String oldPassword, String newPassword, String accessToken) {
        Support.password(newPassword);
        UserAccount user = userMapper.selectById(userId);
        if (user == null || !passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "原口令不正确");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(0);
        if (userMapper.updateById(user) != 1) {
            throw new BizException(ErrorCode.CONFLICT);
        }
        refreshTokenMapper.update(null, Wrappers.<RefreshToken>lambdaUpdate()
                .eq(RefreshToken::getUserId, userId)
                .isNull(RefreshToken::getRevokedAt)
                .set(RefreshToken::getRevokedAt, Utc.now()));
        if (accessToken != null && accessToken.startsWith("Bearer ")) {
            jwtService.parse(accessToken.substring(7).trim()).ifPresent(this::deny);
        }
        auditService.record(userId, "CHANGE_PASSWORD", "USER", userId, "ok");
        return issue(user);
    }

    public UserView me(long userId) {
        return view(userMapper.selectById(userId));
    }

    private void deny(Claims claims) {
        if (claims.getId() != null && claims.getExpiration() != null) {
            denylistService.deny(claims.getId(), LocalDateTime.ofInstant(claims.getExpiration().toInstant(), java.time.ZoneOffset.UTC));
        }
    }

    private RefreshToken findRefresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录已失效");
        }
        RefreshToken stored = refreshTokenMapper.selectOne(Wrappers.<RefreshToken>lambdaQuery()
                .eq(RefreshToken::getTokenHash, Support.sha256(refreshToken)));
        if (stored == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "登录已失效");
        }
        return stored;
    }

    private TokenView issue(UserAccount user) {
        RefreshToken token = new RefreshToken();
        token.setUserId(user.getId());
        String raw = jwtService.newRefreshToken();
        token.setTokenHash(Support.sha256(raw));
        int days = Math.max(properties.jwt().refreshDays(), 1);
        token.setExpiresAt(Utc.now().plusDays(days));
        refreshTokenMapper.insert(token);
        return new TokenView(jwtService.accessToken(user.getId(), user.getRole()), raw, jwtService.accessSeconds(), view(user));
    }

    public static UserView view(UserAccount user) {
        return new UserView(
                Support.sid(user.getId()),
                user.getUsername(),
                user.getRole(),
                user.getTimezone(),
                Support.sid(user.getSceneId()),
                user.getMustChangePassword() != null && user.getMustChangePassword() == 1
        );
    }
}
