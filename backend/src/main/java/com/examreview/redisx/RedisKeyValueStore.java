package com.examreview.redisx;

import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

public class RedisKeyValueStore implements KeyValueStore {
    private final StringRedisTemplate template;

    public RedisKeyValueStore(StringRedisTemplate template) {
        this.template = template;
    }

    @Override
    public void set(String key, String value, Duration ttl) {
        template.opsForValue().set(key, value, ttl);
    }

    @Override
    public String get(String key) {
        return template.opsForValue().get(key);
    }
}
