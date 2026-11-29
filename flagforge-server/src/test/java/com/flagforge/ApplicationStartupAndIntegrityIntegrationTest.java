package com.flagforge;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationStartupAndIntegrityIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Application context starts and ping endpoint returns pong")
    void contextLoadsAndPingWorks() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/v1/ping", Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("pong");
        assertThat(response.getBody().get("service")).isEqualTo("flagforge-server");
    }

    @Test
    @DisplayName("Actuator health endpoint reports UP status")
    void actuatorHealthWorks() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/actuator/health", Map.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("status")).isEqualTo("UP");
    }

    @Test
    @DisplayName("Tenant integrity composite foreign key rejects cross-tenant environment insertion")
    void databaseRejectsCrossTenantEnvironment() {
        // 1. Create Organization A ("Acme Corp")
        UUID orgAId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO organizations (id, name, slug) VALUES (?, ?, ?)",
                orgAId, "Acme Corp", "acme-corp"
        );

        // 2. Create Organization B ("Stark Industries")
        UUID orgBId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO organizations (id, name, slug) VALUES (?, ?, ?)",
                orgBId, "Stark Industries", "stark-industries"
        );

        // 3. Create Project under Organization A
        UUID projAId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO projects (id, organization_id, name, key) VALUES (?, ?, ?, ?)",
                projAId, orgAId, "Core Platform", "core-platform"
        );

        // 4. Attempt to create Environment referencing Project A but scoped to Organization B
        // The composite FK (project_id, organization_id) -> projects(id, organization_id) MUST reject this.
        UUID envId = UUID.randomUUID();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO environments (id, project_id, organization_id, name, key, api_key_prefix, api_key_hash) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?)",
                envId, projAId, orgBId, "Production", "prod", "ff_live_123", "dummy_sha256_hash_value"
        ))
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("fk_environments_project");
    }
}
