package com.flagforge.starter.health;

import com.flagforge.starter.client.FlagForgeClient;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;

public class FlagForgeHealthIndicator implements HealthIndicator {

    private final FlagForgeClient client;

    public FlagForgeHealthIndicator(FlagForgeClient client) {
        this.client = client;
    }

    @Override
    public Health health() {
        if (client.isHealthy()) {
            return Health.up()
                    .withDetail("cachedFlags", client.getLocalSnapshot().size())
                    .build();
        }
        return Health.down()
                .withDetail("status", "Unable to connect or sync with FlagForge server")
                .build();
    }
}
