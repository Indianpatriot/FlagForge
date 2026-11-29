package com.flagforge.starter.annotation;

public class FeatureFlagDisabledException extends RuntimeException {
    public FeatureFlagDisabledException(String flagKey) {
        super("Feature flag '" + flagKey + "' is disabled");
    }
}
