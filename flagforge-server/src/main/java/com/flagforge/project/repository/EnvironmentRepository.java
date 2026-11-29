package com.flagforge.project.repository;

import com.flagforge.project.domain.Environment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EnvironmentRepository extends JpaRepository<Environment, UUID> {
    Optional<Environment> findByApiKeyHash(String apiKeyHash);
    List<Environment> findAllByProjectIdAndOrganizationId(UUID projectId, UUID organizationId);
    Optional<Environment> findByIdAndProjectIdAndOrganizationId(UUID id, UUID projectId, UUID organizationId);
    boolean existsByProjectIdAndOrganizationIdAndKey(UUID projectId, UUID organizationId, String key);
}
