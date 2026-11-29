package com.flagforge.starter.aspect;

import com.flagforge.starter.annotation.FeatureFlag;
import com.flagforge.starter.annotation.FeatureFlagDisabledException;
import com.flagforge.starter.client.FlagForgeClient;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
public class FeatureFlagAspect {

    private final FlagForgeClient client;

    public FeatureFlagAspect(FlagForgeClient client) {
        this.client = client;
    }

    @Around("@annotation(featureFlag)")
    public Object checkFeatureFlag(ProceedingJoinPoint joinPoint, FeatureFlag featureFlag) throws Throwable {
        String flagKey = featureFlag.value();
        boolean enabled = client.boolVariation(flagKey, "anonymous", false);

        if (!enabled) {
            if (featureFlag.fallbackThrows()) {
                throw new FeatureFlagDisabledException(flagKey);
            }
            return null; // Gracefully bypass execution
        }

        return joinPoint.proceed();
    }
}
