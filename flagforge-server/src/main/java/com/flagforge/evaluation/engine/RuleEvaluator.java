package com.flagforge.evaluation.engine;

import com.flagforge.evaluation.model.Condition;
import com.flagforge.evaluation.model.EvaluationContext;
import com.flagforge.evaluation.model.EvaluationResult;
import com.flagforge.evaluation.model.TargetingRule;

import java.util.List;

public class RuleEvaluator {

    /**
     * Pure framework-free evaluation of a feature flag in an environment.
     * Evaluates top to bottom; conditions within a rule are ANDed.
     */
    public EvaluationResult evaluate(
            String flagKey,
            boolean enabled,
            String defaultValue,
            String offValue,
            List<TargetingRule> rules,
            EvaluationContext context
    ) {
        if (!enabled) {
            return EvaluationResult.off(flagKey, offValue != null ? offValue : defaultValue);
        }

        if (rules != null) {
            for (TargetingRule rule : rules) {
                if (matchesRule(rule, context)) {
                    // Check rollout percentage if defined
                    if (rule.rolloutPercentage() != null) {
                        boolean inRollout = RolloutBucketer.isInRollout(
                                flagKey,
                                context.userKey(),
                                rule.rolloutPercentage()
                        );
                        if (!inRollout) {
                            continue; // Rollout check failed, fall through to next rule
                        }
                    }
                    return EvaluationResult.ruleMatch(flagKey, rule.value(), rule.id());
                }
            }
        }

        return EvaluationResult.defaultFallthrough(flagKey, defaultValue);
    }

    private boolean matchesRule(TargetingRule rule, EvaluationContext context) {
        if (rule.conditions() == null || rule.conditions().isEmpty()) {
            return true;
        }

        // All conditions must match (AND)
        for (Condition cond : rule.conditions()) {
            Object attrVal = context.getAttribute(cond.attribute());
            OperatorStrategy strategy = OperatorStrategy.getStrategy(cond.operator());
            if (!strategy.evaluate(attrVal, cond.value())) {
                return false;
            }
        }
        return true;
    }
}
