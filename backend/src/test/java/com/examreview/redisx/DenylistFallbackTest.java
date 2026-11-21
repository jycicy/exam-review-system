package com.examreview.redisx;

import com.examreview.entity.AccessDeny;
import com.examreview.mapper.AccessDenyMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DenylistFallbackTest {
    @Test
    void databaseIsUsedWhenRedisThrows() {
        AccessDenyMapper mapper = mock(AccessDenyMapper.class);
        AccessDeny row = new AccessDeny();
        row.setJti("jti-1");
        row.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        when(mapper.selectById("jti-1")).thenReturn(row);
        KeyValueStore broken = new KeyValueStore() {
            @Override
            public void set(String key, String value, Duration ttl) {
                throw new IllegalStateException("redis down");
            }

            @Override
            public String get(String key) {
                throw new IllegalStateException("redis down");
            }
        };
        DenylistService service = new DenylistService(broken, mapper);
        assertTrue(service.isDenied("jti-1"));
        service.deny("jti-2", LocalDateTime.now().plusMinutes(5));
        verify(mapper).insert(org.mockito.ArgumentMatchers.any(AccessDeny.class));
    }
}
