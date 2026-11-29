package com.flagforge.common.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Counter cacheHits;
    private final Counter cacheMisses;

    public CacheService(StringRedisTemplate redisTemplate, MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.cacheHits = Counter.builder("flagforge.cache.hits")
                .description("Total number of Redis cache hits")
                .register(meterRegistry);
        this.cacheMisses = Counter.builder("flagforge.cache.misses")
                .description("Total number of Redis cache misses")
                .register(meterRegistry);
    }

    public <T> Optional<T> get(String key, Class<T> clazz) {
        try {
            String json = redisTemplate.opsForValue().get(key);
            if (json != null) {
                cacheHits.increment();
                return Optional.of(objectMapper.readValue(json, clazz));
            }
        } catch (Exception e) {
            // Redis failure is non-fatal: fallback to database
            log.warn("Redis read failure for key '{}'. Falling back to database: {}", key, e.getMessage());
        }
        cacheMisses.increment();
        return Optional.empty();
    }

    public void put(String key, Object value, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(value);
            redisTemplate.opsForValue().set(key, json, ttl);
        } catch (Exception e) {
            log.warn("Redis write failure for key '{}': {}", key, e.getMessage());
        }
    }

    public void evict(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.warn("Redis evict failure for key '{}': {}", key, e.getMessage());
        }
    }
}
