package com.flagforge.identity;

import com.flagforge.AbstractIntegrationTest;
import com.flagforge.identity.dto.AuthResponse;
import com.flagforge.identity.dto.CurrentUserResponse;
import com.flagforge.identity.dto.LoginRequest;
import com.flagforge.identity.dto.SignupRequest;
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

import static org.assertj.core.api.Assertions.assertThat;

class IdentitySliceIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Signup then login succeeds with valid token and user details")
    void signupThenLoginSucceeds() {
        SignupRequest signup = new SignupRequest(
                "Alice Engineer",
                "alice@acme.test",
                "Str0ngPassword!",
                "Acme Corp"
        );

        ResponseEntity<AuthResponse> signupRes = restTemplate.postForEntity(
                "/api/v1/auth/signup",
                signup,
                AuthResponse.class
        );
        assertThat(signupRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(signupRes.getBody()).isNotNull();
        assertThat(signupRes.getBody().token()).isNotBlank();
        assertThat(signupRes.getBody().organizationName()).isEqualTo("Acme Corp");

        LoginRequest login = new LoginRequest("alice@acme.test", "Str0ngPassword!", null);
        ResponseEntity<AuthResponse> loginRes = restTemplate.postForEntity(
                "/api/v1/auth/login",
                login,
                AuthResponse.class
        );
        assertThat(loginRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(loginRes.getBody()).isNotNull();
        assertThat(loginRes.getBody().token()).isNotBlank();
        assertThat(loginRes.getBody().userId()).isEqualTo(signupRes.getBody().userId());
        assertThat(loginRes.getBody().organizationId()).isEqualTo(signupRes.getBody().organizationId());
    }

    @Test
    @DisplayName("Duplicate email returns 409 Conflict with ProblemDetail")
    void duplicateEmailReturns409() {
        SignupRequest userA = new SignupRequest(
                "Bob Developer",
                "bob@acme.test",
                "Str0ngPassword!",
                "Bob Org"
        );
        restTemplate.postForEntity("/api/v1/auth/signup", userA, AuthResponse.class);

        SignupRequest userB = new SignupRequest(
                "Bob Duplicate",
                "bob@acme.test",
                "AnotherPassword123!",
                "Bob Other Org"
        );
        ResponseEntity<ProblemDetail> conflictRes = restTemplate.postForEntity(
                "/api/v1/auth/signup",
                userB,
                ProblemDetail.class
        );

        assertThat(conflictRes.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(conflictRes.getBody()).isNotNull();
        assertThat(conflictRes.getBody().getDetail()).contains("already exists");
    }

    @Test
    @DisplayName("Wrong password returns 401 with generic message preventing user enumeration")
    void wrongPasswordReturns401() {
        SignupRequest user = new SignupRequest(
                "Charlie Admin",
                "charlie@acme.test",
                "CorrectPassword123!",
                "Charlie Org"
        );
        restTemplate.postForEntity("/api/v1/auth/signup", user, AuthResponse.class);

        LoginRequest wrongLogin = new LoginRequest("charlie@acme.test", "WrongPassword999!", null);
        ResponseEntity<ProblemDetail> loginRes = restTemplate.postForEntity(
                "/api/v1/auth/login",
                wrongLogin,
                ProblemDetail.class
        );

        assertThat(loginRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(loginRes.getBody()).isNotNull();
        assertThat(loginRes.getBody().getDetail()).isEqualTo("Invalid email or password");
    }

    @Test
    @DisplayName("/api/v1/me without token returns 401, with valid token returns correct org")
    void meEndpointSecuredAndReturnsOrg() {
        // Without token
        ResponseEntity<ProblemDetail> unauthRes = restTemplate.getForEntity("/api/v1/me", ProblemDetail.class);
        assertThat(unauthRes.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // Signup and get token
        SignupRequest signup = new SignupRequest(
                "Diana Lead",
                "diana@acme.test",
                "SecurePass1234!",
                "Diana Ventures"
        );
        ResponseEntity<AuthResponse> signupRes = restTemplate.postForEntity(
                "/api/v1/auth/signup",
                signup,
                AuthResponse.class
        );
        assertThat(signupRes.getBody()).isNotNull();
        String token = signupRes.getBody().token();

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<CurrentUserResponse> meRes = restTemplate.exchange(
                "/api/v1/me",
                HttpMethod.GET,
                entity,
                CurrentUserResponse.class
        );

        assertThat(meRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        CurrentUserResponse me = meRes.getBody();
        assertThat(me).isNotNull();
        assertThat(me.email()).isEqualTo("diana@acme.test");
        assertThat(me.organizationName()).isEqualTo("Diana Ventures");
        assertThat(me.role()).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Tenant isolation: token for Alice cannot access or leak Bob's organization context")
    void tokenScopedToSpecificTenant() {
        // Alice at Acme Corp
        SignupRequest alice = new SignupRequest(
                "Alice Engineer",
                "alice-tenant@acme.test",
                "StrongPass123!",
                "Acme Corp"
        );
        AuthResponse aliceAuth = restTemplate.postForEntity(
                "/api/v1/auth/signup",
                alice,
                AuthResponse.class
        ).getBody();
        assertThat(aliceAuth).isNotNull();

        // Bob at Stark Labs
        SignupRequest bob = new SignupRequest(
                "Bob Scientist",
                "bob-tenant@stark.test",
                "StrongPass456!",
                "Stark Labs"
        );
        AuthResponse bobAuth = restTemplate.postForEntity(
                "/api/v1/auth/signup",
                bob,
                AuthResponse.class
        ).getBody();
        assertThat(bobAuth).isNotNull();

        // Query /me using Alice's token
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(aliceAuth.token());
        ResponseEntity<CurrentUserResponse> aliceMe = restTemplate.exchange(
                "/api/v1/me",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                CurrentUserResponse.class
        );

        assertThat(aliceMe.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(aliceMe.getBody()).isNotNull();
        // Alice's token strictly resolves only Alice's org, never Bob's
        assertThat(aliceMe.getBody().organizationId()).isEqualTo(aliceAuth.organizationId());
        assertThat(aliceMe.getBody().organizationId()).isNotEqualTo(bobAuth.organizationId());
    }
}
