package com.flagforge.audit.web;

import com.flagforge.audit.domain.AuditLog;
import com.flagforge.audit.dto.AuditLogResponse;
import com.flagforge.audit.repository.AuditLogRepository;
import com.flagforge.common.dto.PageResponse;
import com.flagforge.common.error.AppException;
import com.flagforge.common.error.ResourceNotFoundException;
import com.flagforge.common.tenant.TenantContext;
import com.flagforge.project.repository.ProjectRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/audit")
@PreAuthorize("hasAnyRole('ADMIN', 'EDITOR')")
public class AuditLogController {

    private final AuditLogRepository auditLogRepository;
    private final ProjectRepository projectRepository;

    public AuditLogController(AuditLogRepository auditLogRepository, ProjectRepository projectRepository) {
        this.auditLogRepository = auditLogRepository;
        this.projectRepository = projectRepository;
    }

    @GetMapping
    public ResponseEntity<PageResponse<AuditLogResponse>> getAuditLogs(
            @PathVariable UUID projectId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String actorUserId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable
    ) {
        UUID orgId = TenantContext.getCurrentTenant();
        if (orgId == null) {
            throw new AppException("Tenant missing", HttpStatus.UNAUTHORIZED);
        }

        // Return 404 if project belongs to another tenant
        projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        Page<AuditLog> page = auditLogRepository.searchAuditLogs(
                orgId, projectId, entityType, actorUserId, from, to, pageable
        );

        List<AuditLogResponse> content = page.getContent().stream()
                .map(a -> new AuditLogResponse(
                        a.getId(),
                        a.getOrganizationId(),
                        a.getProjectId(),
                        a.getActorUserId(),
                        a.getAction(),
                        a.getEntityType(),
                        a.getEntityId(),
                        a.getBeforeJson(),
                        a.getAfterJson(),
                        a.getCreatedAt()
                ))
                .toList();

        return ResponseEntity.ok(new PageResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        ));
    }
}
