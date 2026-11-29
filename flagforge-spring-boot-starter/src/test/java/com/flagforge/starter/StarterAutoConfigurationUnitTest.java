package com.flagforge.starter;

import com.flagforge.starter.annotation.FeatureFlag;
import com.flagforge.starter.annotation.FeatureFlagDisabledException;
import com.flagforge.starter.aspect.FeatureFlagAspect;
import com.flagforge.starter.client.FlagForgeClient;
import com.flagforge.starter.config.FlagForgeAutoConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StarterAutoConfigurationUnitTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FlagForgeAutoConfiguration.class));

    @Test
    @DisplayName("Auto-configuration loads FlagForgeClient and FeatureFlagAspect beans cleanly")
    void autoConfigurationLoads() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(FlagForgeClient.class);
            assertThat(context).hasSingleBean(FeatureFlagAspect.class);
        });
    }

    static class SampleService {
        @FeatureFlag("new-billing")
        public String executeNewBilling() {
            return "SUCCESS";
        }
    }

    @Test
    @DisplayName("FeatureFlag aspect throws FeatureFlagDisabledException when flag is off")
    void featureFlagAspectThrowsWhenDisabled() throws Throwable {
        FlagForgeClient mockClient = Mockito.mock(FlagForgeClient.class);
        Mockito.when(mockClient.boolVariation("new-billing", "anonymous", false)).thenReturn(false);

        FeatureFlagAspect aspect = new FeatureFlagAspect(mockClient);
        FeatureFlag annotation = SampleService.class.getMethod("executeNewBilling").getAnnotation(FeatureFlag.class);

        org.aspectj.lang.ProceedingJoinPoint pjp = Mockito.mock(org.aspectj.lang.ProceedingJoinPoint.class);

        assertThatThrownBy(() -> aspect.checkFeatureFlag(pjp, annotation))
                .isInstanceOf(FeatureFlagDisabledException.class)
                .hasMessageContaining("new-billing");
    }
}
