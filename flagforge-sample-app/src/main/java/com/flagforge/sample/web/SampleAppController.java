package com.flagforge.sample.web;

import com.flagforge.starter.annotation.FeatureFlag;
import com.flagforge.starter.client.FlagForgeClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/sample")
public class SampleAppController {

    private final FlagForgeClient flagForgeClient;

    public SampleAppController(FlagForgeClient flagForgeClient) {
        this.flagForgeClient = flagForgeClient;
    }

    // Endpoint 1: Programmatic evaluation with fallback
    @GetMapping("/greeting")
    public ResponseEntity<Map<String, Object>> getGreeting(
            @RequestParam(defaultValue = "guest") String user
    ) {
        boolean showPremiumGreeting = flagForgeClient.boolVariation("premium-greeting", user, false);
        String greeting = showPremiumGreeting
                ? "Welcome valued VIP member " + user + "!"
                : "Hello standard user " + user;

        return ResponseEntity.ok(Map.of(
                "user", user,
                "premiumGreetingEnabled", showPremiumGreeting,
                "message", greeting
        ));
    }

    // Endpoint 2: Declarative method gating via @FeatureFlag
    @GetMapping("/experimental-feature")
    @FeatureFlag("experimental-api")
    public ResponseEntity<Map<String, String>> getExperimentalFeature() {
        return ResponseEntity.ok(Map.of(
                "status", "active",
                "feature", "You are accessing the cutting-edge v2 experimental pipeline!"
        ));
    }
}
