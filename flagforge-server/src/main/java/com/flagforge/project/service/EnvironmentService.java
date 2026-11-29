package com.flagforge.project.service;

import com.flagforge.common.error.AppException;
import com.flagforge.common.error.ResourceConflictException;
import com.flagforge.common.error.ResourceNotFoundException;
import com.flagforge.common.security.ApiKeyGenerator;
import com.flagforge.common.tenant.TenantContext;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.domain.Project;
import com.flagforge.project.dto.CreateEnvironmentRequest;
import com.flagforge.project.dto.EnvironmentResponse;
import com.flagforge.project.repository.EnvironmentRepository;
import com.flagforge.project.repository.ProjectRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class EnvironmentService {

    private final ProjectRepository projectRepository;
    private final EnvironmentRepository environmentRepository;
    private final ApplicationEventPublisher eventPublisher;

    public EnvironmentService(ProjectRepository projectRepository,
                              EnvironmentRepository environmentRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.projectRepository = projectRepository;
        this.environmentRepository = environmentRepository;
        this.eventPublisher = eventPublisher;
    }

    private UUID requireCurrentTenant() {
        UUID tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            throw new AppException("Tenant context missing", HttpStatus.UNAUTHORIZED);
        }
        return tenantId;
    }

    @Transactional(readOnly = true)
    public List<EnvironmentResponse> listEnvironments(UUID projectId) {
        UUID orgId = requireCurrentTenant();
        // Verify project belongs to tenant (returns 404 if not to avoid leaking existence)
        projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        return environmentRepository.findAllByProjectIdAndOrganizationId(projectId, orgId)
                .stream()
                .map(e -> new EnvironmentResponse(
                        e.getId(),
                        e.getProjectId(),
                        e.getOrganizationId(),
                        e.getName(),
                        e.getKey(),
                        e.getApiKeyPrefix(),
                        null,
                        e.getCreatedAt(),
                        e.getUpdatedAt()
                ))
                .toList();
    }

    @Transactional
    public EnvironmentResponse createEnvironment(UUID projectId, CreateEnvironmentRequest request) {
        UUID orgId = requireCurrentTenant();
        Project project = projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        if (environmentRepository.existsByProjectIdAndOrganizationIdAndKey(projectId, orgId, request.key())) {
            throw new ResourceConflictException("Environment with key '" + request.key() + "' already exists in this project");
        }

        ApiKeyGenerator.GeneratedApiKey apiKey = ApiKeyGenerator.generate(request.key());
        Environment env = new Environment(
                project.getId(),
                orgId,
                request.name(),
                request.key(),
                apiKey.prefix(),
                apiKey.sha256Hash()
        );
        Environment saved = environmentRepository.save(env);
        eventPublisher.publishEvent(new com.flagforge.project.event.EnvironmentCreatedEvent(saved.getProjectId(), saved.getId(), saved.getOrganizationId()));

        return new EnvironmentResponse(
                saved.getId(),
                saved.getProjectId(),
                saved.getOrganizationId(),
                saved.getName(),
                saved.getKey(),
                saved.getApiKeyPrefix(),
                apiKey.plaintextKey(), // Plaintext shown once on creation
                saved.getCreatedAt(),
                saved.getUpdatedAt()
        );
    }

    @Transactional
    public EnvironmentResponse rotateApiKey(UUID projectId, UUID envId) {
        UUID orgId = requireCurrentTenant();
        // Return 404 if project or environment belongs to another tenant
        projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        Environment environment = environmentRepository.findByIdAndProjectIdAndOrganizationId(envId, projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment not found: " + envId));

        ApiKeyGenerator.GeneratedApiKey newApiKey = ApiKeyGenerator.generate(environment.getKey());
        environment.setApiKeyPrefix(newApiKey.prefix());
        environment.setApiKeyHash(newApiKey.sha256Hash());
        Environment saved = environmentRepository.save(environment);
        eventPublisher.publishEvent(new com.flagforge.audit.event.AuditEvent(
                orgId, projectId, "admin", "ROTATE_KEY", "ENVIRONMENT", saved.getId().toString(), null, "{\"prefix\":\"" + saved.getApiKeyPrefix() + "\"}"
        ));

        return new EnvironmentResponse(
                saved.getId(),
                saved.getProjectId(),
                saved.getOrganizationId(),
                saved.getName(),
                saved.getKey(),
                saved.getApiKeyPrefix(),
                newApiKey.plaintextKey(), // New plaintext key shown once on rotation
                saved.getCreatedAt(),
                saved.getUpdatedAt()
        );
    }
}
