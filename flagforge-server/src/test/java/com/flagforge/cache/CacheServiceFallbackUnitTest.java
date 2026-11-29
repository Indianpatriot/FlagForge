package com.flagforge.cache;

import com.flagforge.common.cache.CacheService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class CacheServiceFallbackUnitTest {

    @Test
    @DisplayName("Non-fatal Redis failure: falls back to empty Optional without throwing exception")
    void redisFailureFallsBackGracefully() {
        StringRedisTemplate redisTemplate = Mockito.mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = Mockito.mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenThrow(new RedisConnectionFailureException("Redis connection refused"));

        CacheService cacheService = new CacheService(redisTemplate, new SimpleMeterRegistry());

        Optional<String> result = cacheService.get("test-key", String.class);
        assertThat(result).isEmpty(); // Graceful DB fallback
    }
}
