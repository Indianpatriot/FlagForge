package com.flagforge.common.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class CacheInvalidationListener {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationListener.class);
    private final CacheService cacheService;
    private final com.flagforge.realtime.SseStreamManager streamManager;

    public CacheInvalidationListener(CacheService cacheService, com.flagforge.realtime.SseStreamManager streamManager) {
        this.cacheService = cacheService;
        this.streamManager = streamManager;
    }

    /**
     * Invalidate Redis cache and broadcast real-time SSE change event strictly AFTER_COMMIT.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnvironmentConfigChanged(EnvironmentConfigChangedEvent event) {
        String cacheKey = "flagforge:snapshot:" + event.environmentId();
        log.info("Invalidating Redis snapshot cache for environment {}", event.environmentId());
        cacheService.evict(cacheKey);

        // Publish change notification over Redis pub/sub
        streamManager.publishChange(event.environmentId(), System.currentTimeMillis());
    }
}
