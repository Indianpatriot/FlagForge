package com.flagforge.starter.config;

import com.flagforge.starter.aspect.FeatureFlagAspect;
import com.flagforge.starter.client.FlagForgeClient;
import com.flagforge.starter.health.FlagForgeHealthIndicator;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

@AutoConfiguration
@EnableConfigurationProperties(FlagForgeProperties.class)
public class FlagForgeAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public RestTemplate flagForgeRestTemplate() {
        return new RestTemplate();
    }

    @Bean
    @ConditionalOnMissingBean
    public MeterRegistry flagForgeMeterRegistry() {
        return new SimpleMeterRegistry();
    }

    @Bean
    @ConditionalOnMissingBean
    public FlagForgeClient flagForgeClient(
            FlagForgeProperties properties,
            RestTemplate flagForgeRestTemplate,
            MeterRegistry flagForgeMeterRegistry
    ) {
        return new FlagForgeClient(properties, flagForgeRestTemplate, flagForgeMeterRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public FeatureFlagAspect featureFlagAspect(FlagForgeClient flagForgeClient) {
        return new FeatureFlagAspect(flagForgeClient);
    }

    @Bean
    @ConditionalOnClass(name = "org.springframework.boot.actuate.health.HealthIndicator")
    @ConditionalOnMissingBean
    public FlagForgeHealthIndicator flagForgeHealthIndicator(FlagForgeClient flagForgeClient) {
        return new FlagForgeHealthIndicator(flagForgeClient);
    }
}
