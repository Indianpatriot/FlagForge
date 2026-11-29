package com.flagforge.flag.repository;

import com.flagforge.flag.domain.FlagEnvironmentConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FlagEnvironmentConfigRepository extends JpaRepository<FlagEnvironmentConfig, UUID> {
    List<FlagEnvironmentConfig> findAllByFlagIdAndOrganizationId(UUID flagId, UUID organizationId);
    List<FlagEnvironmentConfig> findAllByEnvironmentIdAndOrganizationId(UUID environmentId, UUID organizationId);
    Optional<FlagEnvironmentConfig> findByFlagIdAndEnvironmentIdAndOrganizationId(UUID flagId, UUID environmentId, UUID organizationId);
    boolean existsByFlagIdAndEnvironmentId(UUID flagId, UUID environmentId);
}
