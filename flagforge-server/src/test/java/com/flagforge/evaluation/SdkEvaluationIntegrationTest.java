package com.flagforge.evaluation;

import com.flagforge.AbstractIntegrationTest;
import com.flagforge.evaluation.dto.SdkEnvironmentSnapshot;
import com.flagforge.evaluation.dto.SdkEvaluationRequest;
import com.flagforge.evaluation.dto.SdkEvaluationResponse;
import com.flagforge.flag.domain.FlagType;
import com.flagforge.flag.dto.CreateFlagRequest;
import com.flagforge.flag.dto.UpdateFlagConfigRequest;
import com.flagforge.identity.dto.AuthResponse;
import com.flagforge.identity.dto.SignupRequest;
import com.flagforge.project.dto.CreateProjectRequest;
import com.flagforge.project.dto.EnvironmentResponse;
import com.flagforge.project.dto.ProjectResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SdkEvaluationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("SDK evaluation API: validates API key, evaluates flag, and handles ETag caching")
    void sdkEvaluationFlowWithApiKey() {
        // Setup Org, Project, Flag
        SignupRequest signup = new SignupRequest("SDK User", "sdk-eval@acme.test", "StrongPass123!", "Acme SDK Org");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        HttpHeaders userHeaders = new HttpHeaders();
        userHeaders.setBearerAuth(auth.token());

        CreateProjectRequest projectReq = new CreateProjectRequest("SDK Project", "sdk-project", "");
        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(projectReq, userHeaders),
                ProjectResponse.class
        ).getBody();

        EnvironmentResponse devEnv = project.environments().stream()
                .filter(e -> e.key().equals("dev"))
                .findFirst().orElseThrow();
        String devApiKey = devEnv.apiKeyPlaintext();

        // Create Flag
        CreateFlagRequest flagReq = new CreateFlagRequest("show-banner", "Show Banner", "", FlagType.BOOLEAN);
        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(flagReq, userHeaders),
                Void.class
        );

        // Update Flag Config in dev to true
        UpdateFlagConfigRequest configReq = new UpdateFlagConfigRequest(true, "true");
        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/show-banner/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(configReq, userHeaders),
                Void.class
        );

        // 1. Invalid API Key returns 401 Unauthorized
        HttpHeaders invalidHeaders = new HttpHeaders();
        invalidHeaders.set("X-Environment-Key", "ff_dev_invalid_key_12345");
        ResponseEntity<String> unauthRes = restTemplate.exchange(
                "/api/v1/sdk/evaluate",
                HttpMethod.POST,
                new HttpEntity<>(new SdkEvaluationRequest("show-banner", "user-1", Map.of()), invalidHeaders),
                String.class
        );
        assertThat(unauthRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // 2. Valid API Key evaluates correctly
        HttpHeaders sdkHeaders = new HttpHeaders();
        sdkHeaders.set("X-Environment-Key", devApiKey);
        ResponseEntity<SdkEvaluationResponse> evalRes = restTemplate.exchange(
                "/api/v1/sdk/evaluate",
                HttpMethod.POST,
                new HttpEntity<>(new SdkEvaluationRequest("show-banner", "user-1", Map.of()), sdkHeaders),
                SdkEvaluationResponse.class
        );

        assertThat(evalRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(evalRes.getBody().enabled()).isTrue();
        assertThat(evalRes.getBody().value()).isEqualTo("true");

        // 3. GET /api/v1/sdk/flags returns snapshot with ETag
        ResponseEntity<SdkEnvironmentSnapshot> snapshotRes = restTemplate.exchange(
                "/api/v1/sdk/flags",
                HttpMethod.GET,
                new HttpEntity<>(sdkHeaders),
                SdkEnvironmentSnapshot.class
        );

        assertThat(snapshotRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        String etag = snapshotRes.getHeaders().getETag();
        assertThat(etag).isNotBlank();

        // 4. GET /api/v1/sdk/flags with matching If-None-Match returns 304 NOT_MODIFIED
        HttpHeaders etagHeaders = new HttpHeaders();
        etagHeaders.set("X-Environment-Key", devApiKey);
        etagHeaders.setIfNoneMatch(etag);
        ResponseEntity<Void> notModifiedRes = restTemplate.exchange(
                "/api/v1/sdk/flags",
                HttpMethod.GET,
                new HttpEntity<>(etagHeaders),
                Void.class
        );
        assertThat(notModifiedRes.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
    }
}
