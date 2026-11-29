package com.flagforge.project.repository;

import com.flagforge.project.domain.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {
    Optional<Project> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByOrganizationIdAndKey(UUID organizationId, String key);
    Page<Project> findAllByOrganizationId(UUID organizationId, Pageable pageable);
}
