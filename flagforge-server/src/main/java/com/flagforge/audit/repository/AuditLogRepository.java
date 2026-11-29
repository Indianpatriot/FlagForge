package com.flagforge.audit.repository;

import com.flagforge.audit.domain.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("SELECT a FROM AuditLog a WHERE a.organizationId = :orgId AND a.projectId = :projectId " +
           "AND (:entityType IS NULL OR a.entityType = :entityType) " +
           "AND (:actorUserId IS NULL OR a.actorUserId = :actorUserId) " +
           "AND (cast(:from as timestamp) IS NULL OR a.createdAt >= :from) " +
           "AND (cast(:to as timestamp) IS NULL OR a.createdAt <= :to)")
    Page<AuditLog> searchAuditLogs(
            @Param("orgId") UUID orgId,
            @Param("projectId") UUID projectId,
            @Param("entityType") String entityType,
            @Param("actorUserId") String actorUserId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            Pageable pageable
    );
}
