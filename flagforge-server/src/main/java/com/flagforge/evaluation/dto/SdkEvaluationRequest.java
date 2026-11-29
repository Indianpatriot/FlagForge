package com.flagforge.evaluation.dto;

import java.util.Map;

public record SdkEvaluationRequest(
        String flagKey,
        String userKey,
        Map<String, Object> context
) {
}
