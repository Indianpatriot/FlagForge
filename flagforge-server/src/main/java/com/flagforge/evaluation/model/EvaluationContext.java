package com.flagforge.evaluation.model;

import java.util.Collections;
import java.util.Map;

public record EvaluationContext(
        String userKey,
        Map<String, Object> attributes
) {
    public static EvaluationContext of(String userKey, Map<String, Object> attributes) {
        return new EvaluationContext(userKey != null ? userKey : "", attributes != null ? attributes : Collections.emptyMap());
    }

    public Object getAttribute(String name) {
        if ("userKey".equalsIgnoreCase(name) || "key".equalsIgnoreCase(name) || "id".equalsIgnoreCase(name)) {
            return userKey;
        }
        return attributes.get(name);
    }
}
