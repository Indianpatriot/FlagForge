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

    public CacheInvalidationListener(CacheService cacheService) {
        this.cacheService = cacheService;
    }

    /**
     * Invalidate Redis cache strictly AFTER_COMMIT.
     * 
     * Why after-commit matters:
     * If cache eviction happens before the database transaction commits, a concurrent read
     * request can fetch stale uncommitted DB data, repopulate the Redis cache with stale values,
     * and the subsequent DB commit leaves the cache permanently inconsistent.
     * Evicting AFTER_COMMIT ensures reads will only ever cache committed data.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnvironmentConfigChanged(EnvironmentConfigChangedEvent event) {
        String cacheKey = "flagforge:snapshot:" + event.environmentId();
        log.info("Invalidating Redis snapshot cache for environment {}", event.environmentId());
        cacheService.evict(cacheKey);
    }
}
