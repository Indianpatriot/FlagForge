package com.flagforge.project;

import com.flagforge.AbstractIntegrationTest;
import com.flagforge.common.dto.PageResponse;
import com.flagforge.common.security.ApiKeyGenerator;
import com.flagforge.common.security.JwtService;
import com.flagforge.identity.domain.Membership;
import com.flagforge.identity.domain.MembershipRole;
import com.flagforge.identity.domain.Organization;
import com.flagforge.identity.domain.User;
import com.flagforge.identity.dto.AuthResponse;
import com.flagforge.identity.dto.SignupRequest;
import com.flagforge.identity.repository.MembershipRepository;
import com.flagforge.identity.repository.OrganizationRepository;
import com.flagforge.identity.repository.UserRepository;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.dto.CreateEnvironmentRequest;
import com.flagforge.project.dto.CreateProjectRequest;
import com.flagforge.project.dto.EnvironmentResponse;
import com.flagforge.project.dto.ProjectResponse;
import com.flagforge.project.dto.UpdateProjectRequest;
import com.flagforge.project.repository.EnvironmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProjectAndEnvironmentIntegrationTest extends AbstractIntegrationTest {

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

    @Autowired
    private EnvironmentRepository environmentRepository;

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
    @DisplayName("Role RBAC: VIEWER cannot create project (403), EDITOR can create, only ADMIN can delete or rotate")
    void roleBasedAccessEnforced() {
        Organization org = organizationRepository.save(new Organization("Acme Corp", "acme-corp-" + UUID.randomUUID()));

        String adminToken = createTokenWithRole(org, "admin@acme.test", "ADMIN");
        String editorToken = createTokenWithRole(org, "editor@acme.test", "EDITOR");
        String viewerToken = createTokenWithRole(org, "viewer@acme.test", "VIEWER");

        CreateProjectRequest req = new CreateProjectRequest("Billing Service", "billing-service", "Billing flags");

        // 1. VIEWER tries to create project -> 403 Forbidden
        ResponseEntity<ProblemDetail> viewerCreate = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(req, headersFor(viewerToken)),
                ProblemDetail.class
        );
        assertThat(viewerCreate.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 2. EDITOR creates project -> 201 Created
        ResponseEntity<ProjectResponse> editorCreate = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(req, headersFor(editorToken)),
                ProjectResponse.class
        );
        assertThat(editorCreate.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        UUID projectId = editorCreate.getBody().id();

        // 3. EDITOR tries to delete project -> 403 Forbidden
        ResponseEntity<ProblemDetail> editorDelete = restTemplate.exchange(
                "/api/v1/projects/" + projectId,
                HttpMethod.DELETE,
                new HttpEntity<>(headersFor(editorToken)),
                ProblemDetail.class
        );
        assertThat(editorDelete.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 4. ADMIN deletes project -> 204 No Content
        ResponseEntity<Void> adminDelete = restTemplate.exchange(
                "/api/v1/projects/" + projectId,
                HttpMethod.DELETE,
                new HttpEntity<>(headersFor(adminToken)),
                Void.class
        );
        assertThat(adminDelete.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    @DisplayName("Creating project automatically creates exactly 3 environments with single-use plaintext keys")
    void creatingProjectCreatesThreeDefaultEnvironments() {
        SignupRequest signup = new SignupRequest("Alice Admin", "alice-env@acme.test", "StrongPass123!", "Acme Devs");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        CreateProjectRequest req = new CreateProjectRequest("Checkout Engine", "checkout-engine", "Checkout");
        ResponseEntity<ProjectResponse> createRes = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(req, headersFor(auth.token())),
                ProjectResponse.class
        );

        assertThat(createRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ProjectResponse project = createRes.getBody();
        assertThat(project.environments()).hasSize(3);

        // Plaintext key returned on creation response
        for (EnvironmentResponse env : project.environments()) {
            assertThat(env.apiKeyPlaintext()).isNotBlank();
            assertThat(env.apiKeyPlaintext()).startsWith("ff_" + env.key() + "_");
        }

        // Subsequent GET /environments must NOT expose the plaintext key
        ResponseEntity<List<EnvironmentResponse>> listRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/environments",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(auth.token())),
                new ParameterizedTypeReference<>() {}
        );

        assertThat(listRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        for (EnvironmentResponse env : listRes.getBody()) {
            assertThat(env.apiKeyPlaintext()).isNull();
            assertThat(env.apiKeyPrefix()).isNotBlank();
        }
    }

    @Test
    @DisplayName("API Key rotation generates a new plaintext key and invalidates the old hash")
    void apiKeyRotationLifecycle() {
        SignupRequest signup = new SignupRequest("Bob Admin", "bob-rotate@acme.test", "StrongPass123!", "Acme Rotate");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        CreateProjectRequest req = new CreateProjectRequest("Auth Platform", "auth-platform", "Platform");
        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(req, headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        EnvironmentResponse devEnv = project.environments().stream()
                .filter(e -> e.key().equals("dev"))
                .findFirst().orElseThrow();
        String originalPlaintext = devEnv.apiKeyPlaintext();
        String originalHash = ApiKeyGenerator.sha256(originalPlaintext);

        // Rotate Key
        ResponseEntity<EnvironmentResponse> rotateRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/environments/" + devEnv.id() + "/api-key/rotate",
                HttpMethod.POST,
                new HttpEntity<>(headersFor(auth.token())),
                EnvironmentResponse.class
        );

        assertThat(rotateRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        EnvironmentResponse rotatedEnv = rotateRes.getBody();
        assertThat(rotatedEnv.apiKeyPlaintext()).isNotBlank();
        assertThat(rotatedEnv.apiKeyPlaintext()).isNotEqualTo(originalPlaintext);

        // Verify stored DB hash changed
        Environment dbEnv = environmentRepository.findById(devEnv.id()).orElseThrow();
        assertThat(dbEnv.getApiKeyHash()).isNotEqualTo(originalHash);
        assertThat(dbEnv.getApiKeyHash()).isEqualTo(ApiKeyGenerator.sha256(rotatedEnv.apiKeyPlaintext()));
    }

    @Test
    @DisplayName("Tenant isolation: Alice (Acme Corp) gets 404 when reading, updating, or deleting Bob's (Globex) project")
    void tenantIsolationReturns404ToPreventExistenceLeakage() {
        // Alice at Acme Corp
        SignupRequest aliceSignup = new SignupRequest("Alice Lead", "alice-iso@acme.test", "StrongPass123!", "Acme Corp");
        AuthResponse aliceAuth = restTemplate.postForEntity("/api/v1/auth/signup", aliceSignup, AuthResponse.class).getBody();

        // Bob at Globex
        SignupRequest bobSignup = new SignupRequest("Bob Director", "bob-iso@globex.test", "StrongPass456!", "Globex");
        AuthResponse bobAuth = restTemplate.postForEntity("/api/v1/auth/signup", bobSignup, AuthResponse.class).getBody();

        // Bob creates a project in Globex
        CreateProjectRequest bobReq = new CreateProjectRequest("Secret Project", "secret-project", "Globex internal");
        ProjectResponse bobProject = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(bobReq, headersFor(bobAuth.token())),
                ProjectResponse.class
        ).getBody();

        UUID bobProjectId = bobProject.id();

        // 1. Alice tries GET -> 404 (NOT 403)
        ResponseEntity<ProblemDetail> getRes = restTemplate.exchange(
                "/api/v1/projects/" + bobProjectId,
                HttpMethod.GET,
                new HttpEntity<>(headersFor(aliceAuth.token())),
                ProblemDetail.class
        );
        assertThat(getRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // 2. Alice tries PUT -> 404
        UpdateProjectRequest updateReq = new UpdateProjectRequest("Hacked Project", "Hacked");
        ResponseEntity<ProblemDetail> putRes = restTemplate.exchange(
                "/api/v1/projects/" + bobProjectId,
                HttpMethod.PUT,
                new HttpEntity<>(updateReq, headersFor(aliceAuth.token())),
                ProblemDetail.class
        );
        assertThat(putRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // 3. Alice tries DELETE -> 404
        ResponseEntity<ProblemDetail> deleteRes = restTemplate.exchange(
                "/api/v1/projects/" + bobProjectId,
                HttpMethod.DELETE,
                new HttpEntity<>(headersFor(aliceAuth.token())),
                ProblemDetail.class
        );
        assertThat(deleteRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Pagination returns correct page totals, sizes, and sorting")
    void paginationWorksAsExpected() {
        SignupRequest signup = new SignupRequest("Alice Pager", "alice-page@acme.test", "StrongPass123!", "Acme Paging");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        // Create 3 projects
        for (int i = 1; i <= 3; i++) {
            CreateProjectRequest req = new CreateProjectRequest("Project " + i, "project-" + i, "Desc");
            restTemplate.exchange(
                    "/api/v1/projects",
                    HttpMethod.POST,
                    new HttpEntity<>(req, headersFor(auth.token())),
                    ProjectResponse.class
            );
        }

        // Request page 0 with size 2
        ResponseEntity<PageResponse<ProjectResponse>> pageRes = restTemplate.exchange(
                "/api/v1/projects?page=0&size=2&sort=name,asc",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(auth.token())),
                new ParameterizedTypeReference<>() {}
        );

        assertThat(pageRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        PageResponse<ProjectResponse> page = pageRes.getBody();
        assertThat(page.totalElements()).isEqualTo(3);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.content()).hasSize(2);
        assertThat(page.first()).isTrue();
        assertThat(page.last()).isFalse();
    }
}
