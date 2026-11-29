package com.flagforge.evaluation;

import com.flagforge.evaluation.engine.OperatorStrategy;
import com.flagforge.evaluation.engine.RolloutBucketer;
import com.flagforge.evaluation.engine.RuleEvaluator;
import com.flagforge.evaluation.model.Condition;
import com.flagforge.evaluation.model.EvaluationContext;
import com.flagforge.evaluation.model.EvaluationResult;
import com.flagforge.evaluation.model.Operator;
import com.flagforge.evaluation.model.TargetingRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EvaluatorUnitTest {

    private final RuleEvaluator evaluator = new RuleEvaluator();

    @Test
    @DisplayName("Operator strategy unit tests: all operators evaluate correctly")
    void operatorsEvaluateCorrectly() {
        // EQUALS & NOT_EQUALS
        assertThat(OperatorStrategy.getStrategy(Operator.EQUALS).evaluate("beta", "BETA")).isTrue();
        assertThat(OperatorStrategy.getStrategy(Operator.EQUALS).evaluate("beta", "alpha")).isFalse();
        assertThat(OperatorStrategy.getStrategy(Operator.NOT_EQUALS).evaluate("beta", "alpha")).isTrue();

        // IN & NOT_IN
        assertThat(OperatorStrategy.getStrategy(Operator.IN).evaluate("tier1", "tier1, tier2, tier3")).isTrue();
        assertThat(OperatorStrategy.getStrategy(Operator.IN).evaluate("tier4", "tier1, tier2")).isFalse();
        assertThat(OperatorStrategy.getStrategy(Operator.NOT_IN).evaluate("tier4", "tier1, tier2")).isTrue();

        // CONTAINS & STARTS_WITH
        assertThat(OperatorStrategy.getStrategy(Operator.CONTAINS).evaluate("acme-corp-user", "corp")).isTrue();
        assertThat(OperatorStrategy.getStrategy(Operator.STARTS_WITH).evaluate("prod-server-1", "prod-")).isTrue();

        // GREATER_THAN & LESS_THAN
        assertThat(OperatorStrategy.getStrategy(Operator.GREATER_THAN).evaluate("25", "18")).isTrue();
        assertThat(OperatorStrategy.getStrategy(Operator.GREATER_THAN).evaluate("15", "18")).isFalse();
        assertThat(OperatorStrategy.getStrategy(Operator.LESS_THAN).evaluate("15", "18")).isTrue();
    }

    @Test
    @DisplayName("Disabled flag always returns off value with FLAG_DISABLED reason")
    void disabledFlagReturnsOffValue() {
        EvaluationContext ctx = EvaluationContext.of("user-1", Map.of("country", "US"));
        EvaluationResult result = evaluator.evaluate(
                "checkout-v2",
                false,
                "v2-enabled",
                "v2-disabled",
                List.of(new TargetingRule("r1", "All US", List.of(), "v2-enabled", null)),
                ctx
        );

        assertThat(result.enabled()).isFalse();
        assertThat(result.value()).isEqualTo("v2-disabled");
        assertThat(result.reason()).isEqualTo("FLAG_DISABLED");
    }

    @Test
    @DisplayName("Top-to-bottom rule ordering: first matched rule wins")
    void firstMatchedRuleWins() {
        TargetingRule rule1 = new TargetingRule("r1", "VIPs",
                List.of(new Condition("tier", Operator.EQUALS, "VIP")), "100", null);
        TargetingRule rule2 = new TargetingRule("r2", "Beta Users",
                List.of(new Condition("beta", Operator.EQUALS, "true")), "50", null);

        EvaluationContext ctx = EvaluationContext.of("user-1", Map.of("tier", "VIP", "beta", "true"));
        EvaluationResult result = evaluator.evaluate("discount", true, "0", "0", List.of(rule1, rule2), ctx);

        assertThat(result.value()).isEqualTo("100");
        assertThat(result.matchedRuleId()).isEqualTo("r1");
    }

    @Test
    @DisplayName("Rollout determinism: same user always hashes into same bucket for the same flag")
    void rolloutDeterminism() {
        int b1 = RolloutBucketer.getBucket("feature-x", "user-alice");
        int b2 = RolloutBucketer.getBucket("feature-x", "user-alice");
        int b3 = RolloutBucketer.getBucket("feature-x", "user-bob");

        assertThat(b1).isEqualTo(b2);
        assertThat(b1).isNotEqualTo(b3);
    }

    @Test
    @DisplayName("Rollout monotonicity: every user in at 10% MUST remain in when rollout expands to 20%")
    void rolloutMonotonicity() {
        String flagKey = "experiment-dark-mode";
        int usersTested = 1000;
        int count10 = 0;
        int count20 = 0;

        for (int i = 0; i < usersTested; i++) {
            String userKey = "user-" + i;
            boolean in10 = RolloutBucketer.isInRollout(flagKey, userKey, 10);
            boolean in20 = RolloutBucketer.isInRollout(flagKey, userKey, 20);

            if (in10) {
                count10++;
                // Monotonicity guarantee: if in at 10%, MUST be in at 20%
                assertThat(in20).as("User %s was in at 10%% but dropped at 20%%!", userKey).isTrue();
            }
            if (in20) {
                count20++;
            }
        }

        assertThat(count20).isGreaterThan(count10);
    }
}
