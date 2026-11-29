package com.flagforge.realtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Component
public class SseStreamManager implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(SseStreamManager.class);
    private static final String CHANNEL_PREFIX = "flagforge:events:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Map environmentId -> List of active SseEmitters for this server instance
    private final Map<UUID, CopyOnWriteArrayList<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseStreamManager(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public record ChangeMessage(UUID environmentId, long version) {}

    public SseEmitter subscribe(UUID environmentId, long currentVersion) {
        SseEmitter emitter = new SseEmitter(180_000L); // 3-minute timeout
        emitters.computeIfAbsent(environmentId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> {
            CopyOnWriteArrayList<SseEmitter> list = emitters.get(environmentId);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    emitters.remove(environmentId);
                }
            }
        };

        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());

        // Send initial connect snapshot event
        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of("environmentId", environmentId.toString(), "version", currentVersion)));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }

        return emitter;
    }

    public void publishChange(UUID environmentId, long version) {
        try {
            String payload = objectMapper.writeValueAsString(new ChangeMessage(environmentId, version));
            redisTemplate.convertAndSend(CHANNEL_PREFIX + environmentId, payload);
        } catch (Exception e) {
            log.warn("Failed to publish change event to Redis pub/sub: {}", e.getMessage());
            // Broadcast locally as fallback if Redis is down
            broadcastLocally(environmentId, version);
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            ChangeMessage change = objectMapper.readValue(message.getBody(), ChangeMessage.class);
            broadcastLocally(change.environmentId(), change.version());
        } catch (Exception e) {
            log.warn("Failed to deserialize Redis pub/sub event: {}", e.getMessage());
        }
    }

    public void broadcastLocally(UUID environmentId, long version) {
        CopyOnWriteArrayList<SseEmitter> list = emitters.get(environmentId);
        if (list == null || list.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event()
                        .name("flags-changed")
                        .data(Map.of("environmentId", environmentId.toString(), "version", version)));
            } catch (Exception e) {
                list.remove(emitter);
                emitter.completeWithError(e);
            }
        }
    }
}
