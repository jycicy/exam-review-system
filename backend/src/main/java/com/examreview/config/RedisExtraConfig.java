package com.examreview.config;

import com.examreview.redisx.KeyValueStore;
import com.examreview.redisx.RedisKeyValueStore;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true", matchIfMissing = true)
public class RedisExtraConfig {
    @Bean
    public LettuceClientConfigurationBuilderCustomizer lettuceTimeouts() {
        return builder -> builder
                .commandTimeout(Duration.ofMillis(400))
                .clientOptions(ClientOptions.builder()
                        .socketOptions(SocketOptions.builder().connectTimeout(Duration.ofMillis(400)).build())
                        .build());
    }

    @Bean
    public KeyValueStore keyValueStore(StringRedisTemplate template) {
        return new RedisKeyValueStore(template);
    }
}
