package com.flagforge.audit;

import com.flagforge.AbstractIntegrationTest;
import com.flagforge.audit.dto.AuditLogResponse;
import com.flagforge.common.dto.PageResponse;
import com.flagforge.common.security.JwtService;
import com.flagforge.flag.domain.FlagType;
import com.flagforge.flag.dto.CreateFlagRequest;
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
import com.flagforge.project.dto.CreateProjectRequest;
import com.flagforge.project.dto.ProjectResponse;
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

import static org.assertj.core.api.Assertions.assertThat;

class AuditLogIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private JwtService jwtService;

    private HttpHeaders headersFor(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    @Test
    @DisplayName("Audit log records mutation events, denies VIEWER (403), and enforces tenant isolation (404)")
    void auditLogFlowAndSecurity() {
        SignupRequest signup = new SignupRequest("Audit Admin", "audit-admin@acme.test", "StrongPass123!", "Acme Audit");
        AuthResponse auth = restTemplate.postForEntity("/api/v1/auth/signup", signup, AuthResponse.class).getBody();

        // Create Project & Flag
        ProjectResponse project = restTemplate.exchange(
                "/api/v1/projects",
                HttpMethod.POST,
                new HttpEntity<>(new CreateProjectRequest("Audit Proj", "audit-proj", ""), headersFor(auth.token())),
                ProjectResponse.class
        ).getBody();

        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags",
                HttpMethod.POST,
                new HttpEntity<>(new CreateFlagRequest("log-flag", "Log Flag", "", FlagType.BOOLEAN), headersFor(auth.token())),
                Void.class
        );

        // Update Flag config -> triggers audit event
        restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/flags/log-flag/environments/dev",
                HttpMethod.PUT,
                new HttpEntity<>(new UpdateFlagConfigRequest(true, "true"), headersFor(auth.token())),
                Void.class
        );

        // 1. Query Audit Logs as ADMIN -> 200 OK with recorded row
        ResponseEntity<PageResponse<AuditLogResponse>> auditRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/audit",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(auth.token())),
                new ParameterizedTypeReference<>() {}
        );
        assertThat(auditRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(auditRes.getBody().totalElements()).isGreaterThan(0);
        AuditLogResponse entry = auditRes.getBody().content().get(0);
        assertThat(entry.action()).isEqualTo("UPDATE");
        assertThat(entry.entityType()).isEqualTo("FLAG_CONFIG");

        // 2. Query as VIEWER -> 403 Forbidden
        Organization org = organizationRepository.findById(auth.organizationId()).orElseThrow();
        User viewerUser = userRepository.save(new User("audit-viewer@acme.test", "hash", "Viewer"));
        membershipRepository.save(new Membership(org, viewerUser, MembershipRole.VIEWER));
        String viewerToken = jwtService.generateToken(viewerUser.getId(), viewerUser.getEmail(), org.getId(), "VIEWER");

        ResponseEntity<ProblemDetail> viewerRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/audit",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(viewerToken)),
                ProblemDetail.class
        );
        assertThat(viewerRes.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 3. Query from another tenant -> 404 Not Found
        SignupRequest globex = new SignupRequest("Globex Admin", "globex-audit@globex.test", "StrongPass123!", "Globex Audit");
        AuthResponse globexAuth = restTemplate.postForEntity("/api/v1/auth/signup", globex, AuthResponse.class).getBody();

        ResponseEntity<ProblemDetail> foreignRes = restTemplate.exchange(
                "/api/v1/projects/" + project.id() + "/audit",
                HttpMethod.GET,
                new HttpEntity<>(headersFor(globexAuth.token())),
                ProblemDetail.class
        );
        assertThat(foreignRes.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
