package com.flagforge.evaluation.model;

public record EvaluationResult(
        String flagKey,
        boolean enabled,
        String value,
        String reason,
        String matchedRuleId
) {
    public static EvaluationResult off(String flagKey, String offValue) {
        return new EvaluationResult(flagKey, false, offValue, "FLAG_DISABLED", null);
    }

    public static EvaluationResult ruleMatch(String flagKey, String value, String ruleId) {
        return new EvaluationResult(flagKey, true, value, "RULE_MATCH", ruleId);
    }

    public static EvaluationResult defaultFallthrough(String flagKey, String defaultValue) {
        return new EvaluationResult(flagKey, true, defaultValue, "DEFAULT_FALLTHROUGH", null);
    }
}
