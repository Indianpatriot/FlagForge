package com.flagforge.evaluation.model;

import java.util.List;

public record TargetingRule(
        String id,
        String name,
        List<Condition> conditions,
        String value,
        Integer rolloutPercentage // Optional: 0 - 100
) {
}
