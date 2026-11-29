package com.flagforge.project.domain;

import com.flagforge.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.hibernate.annotations.TenantId;

import java.util.UUID;

@Entity
@Table(name = "projects")
public class Project extends BaseEntity {

    @TenantId
    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "key", nullable = false, length = 50)
    private String key;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    protected Project() {
        // JPA requirement
    }

    public Project(UUID organizationId, String name, String key, String description) {
        this.organizationId = organizationId;
        this.name = name;
        this.key = key;
        this.description = description;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
