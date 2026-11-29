package com.flagforge.starter.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagforge.starter.config.FlagForgeProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class FlagForgeClient {

    private static final Logger log = LoggerFactory.getLogger(FlagForgeClient.class);

    private final FlagForgeProperties properties;
    private final RestTemplate restTemplate;
    private final Counter evalCounter;
    private final Map<String, String> localSnapshot = new ConcurrentHashMap<>();
    private String currentEtag;
    private volatile boolean healthy = false;

    public FlagForgeClient(FlagForgeProperties properties, RestTemplate restTemplate, MeterRegistry meterRegistry) {
        this.properties = properties;
        this.restTemplate = restTemplate;
        this.evalCounter = Counter.builder("flagforge.sdk.evaluations")
                .description("Number of client-side feature flag evaluations")
                .register(meterRegistry);
        refreshSnapshot();
    }

    public synchronized void refreshSnapshot() {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            log.warn("FlagForge API key is missing. Using static configured defaults.");
            healthy = false;
            return;
        }

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Environment-Key", properties.getApiKey());
            if (currentEtag != null) {
                headers.setIfNoneMatch(currentEtag);
            }

            ResponseEntity<Map> response = restTemplate.exchange(
                    properties.getBaseUrl() + "/api/v1/sdk/flags",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class
            );

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                currentEtag = response.getHeaders().getETag();
                Map<String, Map<String, Object>> flags = (Map<String, Map<String, Object>>) response.getBody().get("flags");
                if (flags != null) {
                    localSnapshot.clear();
                    flags.forEach((key, config) -> {
                        boolean enabled = Boolean.TRUE.equals(config.get("enabled"));
                        String val = String.valueOf(config.get("defaultValue"));
                        localSnapshot.put(key, enabled ? val : "false");
                    });
                }
                healthy = true;
            } else if (response.getStatusCode() == HttpStatus.NOT_MODIFIED) {
                healthy = true;
            }
        } catch (Exception e) {
            log.warn("Failed to fetch FlagForge snapshot. Falling back to defaults: {}", e.getMessage());
            healthy = false;
        }
    }

    public boolean boolVariation(String flagKey, String userKey, boolean defaultValue) {
        evalCounter.increment();
        String val = localSnapshot.get(flagKey);
        if (val == null) {
            val = properties.getDefaultValues().getOrDefault(flagKey, String.valueOf(defaultValue));
        }
        return Boolean.parseBoolean(val);
    }

    public String stringVariation(String flagKey, String userKey, String defaultValue) {
        evalCounter.increment();
        String val = localSnapshot.get(flagKey);
        return val != null ? val : properties.getDefaultValues().getOrDefault(flagKey, defaultValue);
    }

    public double numberVariation(String flagKey, String userKey, double defaultValue) {
        evalCounter.increment();
        String val = localSnapshot.get(flagKey);
        if (val == null) {
            val = properties.getDefaultValues().getOrDefault(flagKey, String.valueOf(defaultValue));
        }
        try {
            return Double.parseDouble(val);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public boolean isHealthy() {
        return healthy;
    }

    public Map<String, String> getLocalSnapshot() {
        return Collections.unmodifiableMap(localSnapshot);
    }
}
