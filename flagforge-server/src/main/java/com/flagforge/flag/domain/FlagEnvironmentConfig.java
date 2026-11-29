package com.flagforge.flag.domain;

import com.flagforge.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "flag_environment_configs")
public class FlagEnvironmentConfig extends BaseEntity {

    @Column(name = "project_id", nullable = false, updatable = false)
    private UUID projectId;

    @Column(name = "environment_id", nullable = false, updatable = false)
    private UUID environmentId;

    @Column(name = "flag_id", nullable = false, updatable = false)
    private UUID flagId;

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    @Column(name = "value", nullable = false, columnDefinition = "TEXT")
    private String value;

    @Column(name = "rules", nullable = false, columnDefinition = "jsonb")
    private String rules = "[]";

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected FlagEnvironmentConfig() {
    }

    public FlagEnvironmentConfig(UUID projectId, UUID environmentId, UUID flagId, UUID organizationId, boolean enabled, String value) {
        this.projectId = projectId;
        this.environmentId = environmentId;
        this.flagId = flagId;
        this.organizationId = organizationId;
        this.enabled = enabled;
        this.value = value;
        this.version = 0L;
    }

    public UUID getProjectId() {
        return projectId;
    }

    public UUID getEnvironmentId() {
        return environmentId;
    }

    public UUID getFlagId() {
        return flagId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getRules() {
        return rules;
    }

    public void setRules(String rules) {
        this.rules = rules;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
