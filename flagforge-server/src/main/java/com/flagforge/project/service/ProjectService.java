package com.flagforge.project.service;

import com.flagforge.common.dto.PageResponse;
import com.flagforge.common.error.AppException;
import com.flagforge.common.error.ResourceConflictException;
import com.flagforge.common.error.ResourceNotFoundException;
import com.flagforge.common.security.ApiKeyGenerator;
import com.flagforge.common.tenant.TenantContext;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.domain.Project;
import com.flagforge.project.dto.CreateProjectRequest;
import com.flagforge.project.dto.EnvironmentResponse;
import com.flagforge.project.dto.ProjectResponse;
import com.flagforge.project.dto.UpdateProjectRequest;
import com.flagforge.project.repository.EnvironmentRepository;
import com.flagforge.project.repository.ProjectRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final EnvironmentRepository environmentRepository;

    public ProjectService(ProjectRepository projectRepository, EnvironmentRepository environmentRepository) {
        this.projectRepository = projectRepository;
        this.environmentRepository = environmentRepository;
    }

    private UUID requireCurrentTenant() {
        UUID tenantId = TenantContext.getCurrentTenant();
        if (tenantId == null) {
            throw new AppException("Tenant context missing", HttpStatus.UNAUTHORIZED);
        }
        return tenantId;
    }

    @Transactional
    public ProjectResponse createProject(CreateProjectRequest request) {
        UUID orgId = requireCurrentTenant();

        if (projectRepository.existsByOrganizationIdAndKey(orgId, request.key())) {
            throw new ResourceConflictException("Project with key '" + request.key() + "' already exists in this organization");
        }

        Project project = new Project(orgId, request.name(), request.key(), request.description());
        Project savedProject = projectRepository.save(project);

        // Automatically create three default environments: dev, staging, prod
        String[][] defaultEnvs = {
                {"Development", "dev"},
                {"Staging", "staging"},
                {"Production", "prod"}
        };

        List<EnvironmentResponse> envResponses = new ArrayList<>();
        for (String[] def : defaultEnvs) {
            String envName = def[0];
            String envKey = def[1];

            ApiKeyGenerator.GeneratedApiKey apiKey = ApiKeyGenerator.generate(envKey);
            Environment env = new Environment(
                    savedProject.getId(),
                    orgId,
                    envName,
                    envKey,
                    apiKey.prefix(),
                    apiKey.sha256Hash()
            );
            Environment savedEnv = environmentRepository.save(env);
            envResponses.add(new EnvironmentResponse(
                    savedEnv.getId(),
                    savedEnv.getProjectId(),
                    savedEnv.getOrganizationId(),
                    savedEnv.getName(),
                    savedEnv.getKey(),
                    savedEnv.getApiKeyPrefix(),
                    apiKey.plaintextKey(), // Plaintext exposed strictly once on creation response
                    savedEnv.getCreatedAt(),
                    savedEnv.getUpdatedAt()
            ));
        }

        return new ProjectResponse(
                savedProject.getId(),
                savedProject.getOrganizationId(),
                savedProject.getName(),
                savedProject.getKey(),
                savedProject.getDescription(),
                savedProject.getCreatedAt(),
                savedProject.getUpdatedAt(),
                envResponses
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectResponse> listProjects(Pageable pageable) {
        UUID orgId = requireCurrentTenant();
        Page<Project> page = projectRepository.findAllByOrganizationId(orgId, pageable);

        List<ProjectResponse> content = page.getContent().stream()
                .map(this::toResponseWithoutPlaintext)
                .toList();

        return new PageResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID projectId) {
        UUID orgId = requireCurrentTenant();
        Project project = projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        return toResponseWithoutPlaintext(project);
    }

    @Transactional
    public ProjectResponse updateProject(UUID projectId, UpdateProjectRequest request) {
        UUID orgId = requireCurrentTenant();
        Project project = projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        project.setName(request.name());
        project.setDescription(request.description());
        Project saved = projectRepository.save(project);

        return toResponseWithoutPlaintext(saved);
    }

    @Transactional
    public void deleteProject(UUID projectId) {
        UUID orgId = requireCurrentTenant();
        Project project = projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        projectRepository.delete(project);
    }

    private ProjectResponse toResponseWithoutPlaintext(Project project) {
        List<Environment> envs = environmentRepository.findAllByProjectIdAndOrganizationId(project.getId(), project.getOrganizationId());
        List<EnvironmentResponse> envResponses = envs.stream()
                .map(e -> new EnvironmentResponse(
                        e.getId(),
                        e.getProjectId(),
                        e.getOrganizationId(),
                        e.getName(),
                        e.getKey(),
                        e.getApiKeyPrefix(),
                        null, // Never show plaintext on read/list
                        e.getCreatedAt(),
                        e.getUpdatedAt()
                ))
                .toList();

        return new ProjectResponse(
                project.getId(),
                project.getOrganizationId(),
                project.getName(),
                project.getKey(),
                project.getDescription(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                envResponses
        );
    }
}
