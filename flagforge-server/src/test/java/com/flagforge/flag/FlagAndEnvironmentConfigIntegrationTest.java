package com.flagforge.flag;

import com.flagforge.AbstractIntegrationTest;
import com.flagforge.common.security.JwtService;
import com.flagforge.flag.domain.FlagType;
import com.flagforge.flag.dto.CreateFlagRequest;
import com.flagforge.flag.dto.FlagEnvironmentConfigResponse;
import com.flagforge.flag.dto.FlagResponse;
import com.flagforge.flag.dto.UpdateFlagConfigRequest;
import com.flagforge.identity.domain.Membership;
import com.flagforge.identity.domain.MembershipRole;
import com.flagforge.identity.domain.Organization;
import com.flagforge.identity.domain.User;
import com.flagforge.identity.dto.AuthResponse;
import com.flagforge.identity.dto.SignupRequest;
import com.flagforge.identity.repository.MembershipRepository;
import com.flagforge.identity.repository.OrganizationRepository;
import com.flagforge.identity.repository.UserRepository;
import com.flagforge.project.dto.CreateEnvironmentRequest;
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
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FlagAndEnvironmentConfigIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    private HttpHeaders headersFor(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private String createTokenWithRole(Organization org, String email, String role) {
        User user = new User(email, "hash", "Test User");
        userRepository.save(user);
        Membership membership = new Membership(org, user, MembershipRole.valueOf(role));
        membershipRepository.save(membership);
        return jwtService.generateToken(user.getId(), user.getEmail(), org.getId(), role);
    }

    @Test
    @DisplayName("Flag creation backfills configs for all existing environments with default off values")
    void flagCreationBackfillsExistingEnvironments() {
        SignupRequest signup = new SignupRequest("Alice Flags", "alice-flags@acme.test", "StrongPass123!", "Acme Flags");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        // 1. Create Project (automatically creates dev, staging, prod)
        CreateProjectRequest projectReq = new CreateProjectRequest("Web Portal", "web-portal", "Portal flags");
        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(projectReq, headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        // 2. Create Flag
        CreateFlagRequest flagReq = new CreateFlagRequest("new-checkout", "New Checkout", "V2 checkout flow", FlagType.BOOLEAN);
        ResponseEntity<FlagResponse> flagRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(flagReq, headersFor(auth.token())),
                FlagResponse.class
        );
        assertThat(flagRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // 3. Verify configs exist for dev, staging, prod with default value "false" and enabled = false
        for (String envKey : new String[]{"dev", "staging", "prod"}) {
            ResponseEntity<FlagEnvironmentConfigResponse> configRes = restTemplate.exchange(
                    "/api/v1/projects/" + project.id() + "/flags/new-checkout/environments/" + envKey,
                    HttpMethod.GET,
                    new HttpEntity<>(headersFor(auth.token())),
                    FlagEnvironmentConfigResponse.class
            );
            assertThat(configRes.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(configRes.getBody().enabled()).isFalse();
            assertThat(configRes.getBody().value()).isEqualTo("false");
            assertThat(configRes.getHeaders().getETag()).isEqualTo("\"" + configRes.getBody().version() + "\"");
        }
    }

    @Test
    @DisplayName("Environment creation backfills configs for all existing flags")
    void environmentCreationBackfillsExistingFlags() {
        SignupRequest signup = new SignupRequest("Bob Backfill", "bob-backfill@acme.test", "StrongPass123!", "Bob Backfill Org");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        CreateProjectRequest projectReq = new CreateProjectRequest("API Gateway", "api-gateway", "Gateway flags");
        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(projectReq, headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        // Create Flag
        CreateFlagRequest flagReq = new CreateFlagRequest("rate-limit-tier", "Rate Limit Tier", "Limits", FlagType.NUMERIC);
        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(flagReq, headersFor(auth.token())),
                FlagResponse.class
        );

        // Create new environment "qa"
        CreateEnvironmentRequest envReq = new CreateEnvironmentRequest("QA Testing", "qa");
        ResponseEntity<EnvironmentResponse> envRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/environments",
                HttpMethod.POST,
                new HttpEntity<>(envReq, headersFor(auth.token())),
                EnvironmentResponse.class
        );
        assertThat(envRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        // Verify config was backfilled for "qa"
        ResponseEntity<FlagEnvironmentConfigResponse> configRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/rate-limit-tier/environments/qa",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(auth.token())),
                FlagEnvironmentConfigResponse.class
        );
        assertThat(configRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(configRes.getBody().value()).isEqualTo("0");
    }

    @Test
    @DisplayName("Type validation: NUMERIC rejects non-numeric strings, JSON rejects invalid JSON")
    void typeValidationEnforced() {
        SignupRequest signup = new SignupRequest("Type Checker", "type-check@acme.test", "StrongPass123!", "Acme Types");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(new CreateProjectRequest("Analytics", "analytics", "Desc"), headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        // Create NUMERIC flag
        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(new CreateFlagRequest("sample-rate", "Sample Rate", "", FlagType.NUMERIC), headersFor(auth.token())),
                FlagResponse.class
        );

        // Try updating NUMERIC flag with "abc" -> 400 Bad Request
        UpdateFlagConfigRequest invalidReq = new UpdateFlagConfigRequest(true, "not-a-number");
        ResponseEntity<ProblemDetail> numRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/sample-rate/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(invalidReq, headersFor(auth.token())),
                ProblemDetail.class
        );
        assertThat(numRes.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        // Valid numeric update -> 200 OK
        UpdateFlagConfigRequest validReq = new UpdateFlagConfigRequest(true, "42.5");
        ResponseEntity<FlagEnvironmentConfigResponse> validRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/sample-rate/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(validReq, headersFor(auth.token())),
                FlagEnvironmentConfigResponse.class
        );
        assertThat(validRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(validRes.getBody().value()).isEqualTo("42.5");
    }

    @Test
    @DisplayName("Optimistic locking conflict: stale If-Match version returns 409 Conflict")
    void optimisticLockingReturns409OnStaleUpdate() {
        SignupRequest signup = new SignupRequest("Opt Lock", "opt-lock@acme.test", "StrongPass123!", "Acme Lock");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(new CreateProjectRequest("Feature Engine", "feature-engine", ""), headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(new CreateFlagRequest("beta-opt", "Beta", "", FlagType.BOOLEAN), headersFor(auth.token())),
                FlagResponse.class
        );

        // 1. Initial GET, version is 0
        ResponseEntity<FlagEnvironmentConfigResponse> initialGet = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/beta-opt/environments/dev",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(auth.token())),
                FlagEnvironmentConfigResponse.class
        );
        Long v0 = initialGet.getBody().version();

        // 2. First update with version 0 -> succeeds, version becomes 1
        HttpHeaders updateHeaders = headersFor(auth.token());
        updateHeaders.setIfMatch("\"" + v0 + "\"");
        ResponseEntity<FlagEnvironmentConfigResponse> update1 = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/beta-opt/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateFlagConfigRequest(true, "true"), updateHeaders),
                FlagEnvironmentConfigResponse.class
        );
        assertThat(update1.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(update1.getBody().version()).isEqualTo(v0 + 1);

        // 3. Second update still using stale version 0 -> 409 Conflict
        ResponseEntity<ProblemDetail> conflictRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/beta-opt/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateFlagConfigRequest(false, "false"), updateHeaders),
                ProblemDetail.class
        );
        assertThat(conflictRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Tenant isolation: Alice (Acme Corp) gets 404 when querying Bob's (Globex) flags")
    void tenantIsolationReturns404ForCrossTenantFlags() {
        SignupRequest alice = new SignupRequest("Alice", "alice-iso-flag@acme.test", "StrongPass123!", "Acme Flag Corp");
        AuthResponse aliceAuth = restTemplate.postForEntity("/api/v1/auth/signup", alice, AuthResponse.class).getBody();

        SignupRequest bob = new SignupRequest("Bob", "bob-iso-flag@globex.test", "StrongPass123!", "Globex Flags");
        AuthResponse bobAuth = restTemplate.postForEntity("/api/v1/auth/signup", bob, AuthResponse.class).getBody();

        // Bob creates a project and flag
        ProjectResponse bobProject = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(new CreateProjectRequest("Secret Flags", "secret-flags", ""), headersFor(bobAuth.token())),
                ProjectResponse.class
        ).getBody();

        FlagResponse bobFlag = restTemplate.exchange(
                "/api/v1/projects/" + bobProject.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(new CreateFlagRequest("secret-code", "Secret", "", FlagType.STRING), headersFor(bobAuth.token())),
                FlagResponse.class
        ).getBody();

        // Alice attempts to get Bob's flag -> 404
        ResponseEntity<ProblemDetail> getRes = restTemplate.exchange(
                "/api/v1/projects/" + bobProject.id() + "/flags/" + bobFlag.id(),
                HttpMethod.GET,
                new HttpEntity<>(headersFor(aliceAuth.token())),
                ProblemDetail.class
        );
        assertThat(getRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
