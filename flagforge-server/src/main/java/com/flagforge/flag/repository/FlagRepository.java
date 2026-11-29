package com.flagforge.flag.repository;

import com.flagforge.flag.domain.Flag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FlagRepository extends JpaRepository<Flag, UUID> {
    Optional<Flag> findByIdAndProjectIdAndOrganizationId(UUID id, UUID projectId, UUID organizationId);
    Optional<Flag> findByProjectIdAndOrganizationIdAndKey(UUID projectId, UUID organizationId, String key);
    boolean existsByProjectIdAndOrganizationIdAndKey(UUID projectId, UUID organizationId, String key);
    List<Flag> findAllByProjectIdAndOrganizationId(UUID projectId, UUID organizationId);

    @Query("SELECT f FROM Flag f WHERE f.projectId = :projectId AND f.organizationId = :organizationId " +
           "AND (:search IS NULL OR LOWER(f.key) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(f.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Flag> searchFlags(@Param("projectId") UUID projectId,
                           @Param("organizationId") UUID organizationId,
                           @Param("search") String search,
                           Pageable pageable);
}
