package com.flagforge.evaluation.dto;

import com.flagforge.evaluation.model.EvaluationResult;
import com.flagforge.flag.domain.FlagType;

public record SdkEvaluationResponse(
        String flagKey,
        boolean enabled,
        String value,
        FlagType type,
        String reason
) {
    public static SdkEvaluationResponse from(EvaluationResult result, FlagType type) {
        return new SdkEvaluationResponse(
                result.flagKey(),
                result.enabled(),
                result.value(),
                type,
                result.reason()
        );
    }
}
