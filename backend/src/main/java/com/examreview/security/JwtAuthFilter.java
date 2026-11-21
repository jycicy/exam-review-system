package com.examreview.security;

import com.examreview.common.ApiResponse;
import com.examreview.common.ErrorCode;
import com.examreview.entity.UserAccount;
import com.examreview.mapper.UserMapper;
import com.examreview.redisx.DenylistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final DenylistService denylistService;
    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, DenylistService denylistService, UserMapper userMapper, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.denylistService = denylistService;
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(7).trim();
        var parsed = jwtService.parse(token);
        if (parsed.isEmpty() || !"access".equals(parsed.get().get("typ"))) {
            write(response, 401, ErrorCode.UNAUTHORIZED, "登录已失效");
            return;
        }
        Claims claims = parsed.get();
        if (denylistService.isDenied(claims.getId())) {
            write(response, 401, ErrorCode.UNAUTHORIZED, "登录已注销");
            return;
        }
        long userId;
        try {
            userId = Long.parseLong(claims.getSubject());
        } catch (NumberFormatException ex) {
            write(response, 401, ErrorCode.UNAUTHORIZED, "登录已失效");
            return;
        }
        UserAccount user = userMapper.selectById(userId);
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            write(response, 401, ErrorCode.UNAUTHORIZED, "账号不可用");
            return;
        }
        String path = request.getRequestURI();
        if (user.getMustChangePassword() != null && user.getMustChangePassword() == 1 && !allowedWhileChanging(path)) {
            write(response, 403, ErrorCode.FORBIDDEN, "请先修改初始口令");
            return;
        }
        LoginUser principal = new LoginUser(user.getId(), user.getUsername(), user.getRole());
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static boolean allowedWhileChanging(String path) {
        return path.startsWith("/api/auth/change-password")
                || path.startsWith("/api/auth/logout")
                || path.startsWith("/api/auth/me")
                || path.startsWith("/api/system/");
    }

    private void write(HttpServletResponse response, int http, ErrorCode code, String message) throws IOException {
        response.setStatus(http);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.fail(code, message)));
    }
}
