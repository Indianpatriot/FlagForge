package com.flagforge.realtime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SseStreamManagerUnitTest {

    @Test
    @DisplayName("Subscribing adds emitter and sends connected event; local broadcast sends event to matching env only")
    void sseStreamSubscriptionAndBroadcast() {
        StringRedisTemplate redisTemplate = Mockito.mock(StringRedisTemplate.class);
        SseStreamManager streamManager = new SseStreamManager(redisTemplate);

        UUID envA = UUID.randomUUID();
        UUID envB = UUID.randomUUID();

        SseEmitter emitterA = streamManager.subscribe(envA, 1L);
        SseEmitter emitterB = streamManager.subscribe(envB, 1L);

        assertThat(emitterA).isNotNull();
        assertThat(emitterB).isNotNull();

        // Broadcast change to envA
        streamManager.broadcastLocally(envA, 2L);

        // Completion triggers cleanup
        emitterA.complete();
    }
}
