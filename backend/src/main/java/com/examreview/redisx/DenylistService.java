package com.examreview.redisx;

import com.examreview.common.Utc;
import com.examreview.entity.AccessDeny;
import com.examreview.mapper.AccessDenyMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class DenylistService {
    private static final Logger log = LoggerFactory.getLogger(DenylistService.class);
    private final KeyValueStore store;
    private final AccessDenyMapper mapper;

    public DenylistService(@Autowired(required = false) KeyValueStore store, AccessDenyMapper mapper) {
        this.store = store;
        this.mapper = mapper;
    }

    public void deny(String jti, LocalDateTime expiresAt) {
        AccessDeny row = new AccessDeny();
        row.setJti(jti);
        row.setExpiresAt(expiresAt);
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException ignored) {
            // already denied
        }
        if (store == null) {
            return;
        }
        try {
            Duration ttl = Duration.between(Utc.now(), expiresAt);
            if (ttl.isNegative() || ttl.isZero()) {
                ttl = Duration.ofSeconds(1);
            }
            store.set("jwt:deny:" + jti, "1", ttl);
        } catch (RuntimeException ex) {
            log.warn("redis unavailable, access token kept on database denylist only");
        }
    }

    public boolean isDenied(String jti) {
        if (store != null) {
            try {
                if ("1".equals(store.get("jwt:deny:" + jti))) {
                    return true;
                }
            } catch (RuntimeException ex) {
                log.warn("redis unavailable, denylist falls back to database");
            }
        }
        AccessDeny row = mapper.selectById(jti);
        return row != null && row.getExpiresAt() != null && row.getExpiresAt().isAfter(Utc.now());
    }
}
