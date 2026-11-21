package com.examreview.redisx;

import java.time.Duration;

public interface KeyValueStore {
    void set(String key, String value, Duration ttl);

    String get(String key);
}
