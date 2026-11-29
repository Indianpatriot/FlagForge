package com.flagforge.flag.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagforge.common.cache.EnvironmentConfigChangedEvent;
import com.flagforge.common.dto.PageResponse;
import com.flagforge.common.error.AppException;
import com.flagforge.common.error.ResourceConflictException;
import com.flagforge.common.error.ResourceNotFoundException;
import com.flagforge.common.tenant.TenantContext;
import com.flagforge.evaluation.model.TargetingRule;
import com.flagforge.flag.domain.Flag;
import com.flagforge.flag.domain.FlagEnvironmentConfig;
import com.flagforge.flag.domain.FlagValueValidator;
import com.flagforge.flag.dto.CreateFlagRequest;
import com.flagforge.flag.dto.FlagEnvironmentConfigResponse;
import com.flagforge.flag.dto.FlagResponse;
import com.flagforge.flag.dto.UpdateFlagConfigRequest;
import com.flagforge.flag.dto.UpdateFlagRequest;
import com.flagforge.flag.repository.FlagEnvironmentConfigRepository;
import com.flagforge.flag.repository.FlagRepository;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.domain.Project;
import com.flagforge.project.repository.EnvironmentRepository;
import com.flagforge.project.repository.ProjectRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class FlagService {

    private final FlagRepository flagRepository;
    private final FlagEnvironmentConfigRepository configRepository;
    private final ProjectRepository projectRepository;
    private final EnvironmentRepository environmentRepository;
    private final org.springframework.context.ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FlagService(FlagRepository flagRepository,
                       FlagEnvironmentConfigRepository configRepository,
                       ProjectRepository projectRepository,
                       EnvironmentRepository environmentRepository,
                       org.springframework.context.ApplicationEventPublisher eventPublisher) {
        this.flagRepository = flagRepository;
        this.configRepository = configRepository;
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

    private Project requireProject(UUID projectId, UUID orgId) {
        return projectRepository.findByIdAndOrganizationId(projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
    }

    @Transactional
    public FlagResponse createFlag(UUID projectId, CreateFlagRequest request) {
        UUID orgId = requireCurrentTenant();
        Project project = requireProject(projectId, orgId);

        if (flagRepository.existsByProjectIdAndOrganizationIdAndKey(projectId, orgId, request.key())) {
            throw new ResourceConflictException("Flag with key '" + request.key() + "' already exists in project");
        }

        Flag flag = new Flag(project.getId(), orgId, request.key(), request.name(), request.description(), request.type());
        Flag savedFlag = flagRepository.save(flag);

        // When a flag is created, backfill config rows for every existing environment in project (disabled, default value)
        List<Environment> environments = environmentRepository.findAllByProjectIdAndOrganizationId(projectId, orgId);
        String defaultValue = request.type().getDefaultValue();
        for (Environment env : environments) {
            FlagEnvironmentConfig config = new FlagEnvironmentConfig(
                    projectId,
                    env.getId(),
                    savedFlag.getId(),
                    orgId,
                    false,
                    defaultValue
            );
            configRepository.save(config);
        }

        return toFlagResponse(savedFlag);
    }

    @Transactional(readOnly = true)
    public PageResponse<FlagResponse> listFlags(UUID projectId, String search, Pageable pageable) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Page<Flag> page = flagRepository.searchFlags(projectId, orgId, search, pageable);
        List<FlagResponse> content = page.getContent().stream().map(this::toFlagResponse).toList();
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
    public FlagResponse getFlag(UUID projectId, UUID flagId) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Flag flag = flagRepository.findByIdAndProjectIdAndOrganizationId(flagId, projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Flag not found: " + flagId));
        return toFlagResponse(flag);
    }

    @Transactional
    public FlagResponse updateFlag(UUID projectId, UUID flagId, UpdateFlagRequest request) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Flag flag = flagRepository.findByIdAndProjectIdAndOrganizationId(flagId, projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Flag not found: " + flagId));

        flag.setName(request.name());
        flag.setDescription(request.description());
        return toFlagResponse(flagRepository.save(flag));
    }

    @Transactional
    public void deleteFlag(UUID projectId, UUID flagId) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Flag flag = flagRepository.findByIdAndProjectIdAndOrganizationId(flagId, projectId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Flag not found: " + flagId));
        flagRepository.delete(flag);
    }

    @Transactional(readOnly = true)
    public FlagEnvironmentConfigResponse getEnvironmentConfig(UUID projectId, String flagKey, String envKey) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Flag flag = flagRepository.findByProjectIdAndOrganizationIdAndKey(projectId, orgId, flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Flag with key '" + flagKey + "' not found"));

        Environment env = environmentRepository.findAllByProjectIdAndOrganizationId(projectId, orgId).stream()
                .filter(e -> e.getKey().equalsIgnoreCase(envKey))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Environment with key '" + envKey + "' not found"));

        FlagEnvironmentConfig config = configRepository.findByFlagIdAndEnvironmentIdAndOrganizationId(flag.getId(), env.getId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Config for flag '" + flagKey + "' in environment '" + envKey + "' not found"));

        return toConfigResponse(config, flag.getKey(), env.getKey());
    }

    @Transactional
    public FlagEnvironmentConfigResponse updateEnvironmentConfig(UUID projectId, String flagKey, String envKey,
                                                                 UpdateFlagConfigRequest request, Long expectedVersion) {
        UUID orgId = requireCurrentTenant();
        requireProject(projectId, orgId);

        Flag flag = flagRepository.findByProjectIdAndOrganizationIdAndKey(projectId, orgId, flagKey)
                .orElseThrow(() -> new ResourceNotFoundException("Flag with key '" + flagKey + "' not found"));

        Environment env = environmentRepository.findAllByProjectIdAndOrganizationId(projectId, orgId).stream()
                .filter(e -> e.getKey().equalsIgnoreCase(envKey))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Environment with key '" + envKey + "' not found"));

        // Validate type constraints (e.g. reject non-numeric string for NUMERIC, invalid json for JSON)
        FlagValueValidator.validate(flag.getType(), request.value());

        FlagEnvironmentConfig config = configRepository.findByFlagIdAndEnvironmentIdAndOrganizationId(flag.getId(), env.getId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Config not found"));

        if (expectedVersion != null && !config.getVersion().equals(expectedVersion)) {
            throw new ResourceConflictException("Stale update conflict: provided version " + expectedVersion +
                    " does not match current version " + config.getVersion());
        }

        config.setEnabled(request.enabled());
        config.setValue(request.value());
        if (request.rules() != null) {
            try {
                config.setRules(objectMapper.writeValueAsString(request.rules()));
            } catch (Exception e) {
                throw new AppException("Failed to serialize targeting rules", HttpStatus.BAD_REQUEST);
            }
        }

        try {
            String beforeJson = "{\"enabled\":" + config.isEnabled() + ",\"value\":\"" + config.getValue() + "\"}";
            FlagEnvironmentConfig saved = configRepository.saveAndFlush(config);
            String afterJson = "{\"enabled\":" + saved.isEnabled() + ",\"value\":\"" + saved.getValue() + "\"}";

            eventPublisher.publishEvent(new EnvironmentConfigChangedEvent(env.getId(), projectId, orgId));
            eventPublisher.publishEvent(new com.flagforge.audit.event.AuditEvent(
                    orgId, projectId, "user", "UPDATE", "FLAG_CONFIG", saved.getId().toString(), beforeJson, afterJson
            ));
            return toConfigResponse(saved, flag.getKey(), env.getKey());
        } catch (OptimisticLockingFailureException e) {
            throw new ResourceConflictException("Optimistic lock conflict: config was updated by another transaction");
        }
    }

    /**
     * Backfills configurations for all existing flags when a new environment is created later.
     */
    @Transactional
    public void backfillForNewEnvironment(UUID projectId, UUID environmentId, UUID orgId) {
        List<Flag> flags = flagRepository.findAllByProjectIdAndOrganizationId(projectId, orgId);
        for (Flag flag : flags) {
            if (!configRepository.existsByFlagIdAndEnvironmentId(flag.getId(), environmentId)) {
                FlagEnvironmentConfig config = new FlagEnvironmentConfig(
                        projectId,
                        environmentId,
                        flag.getId(),
                        orgId,
                        false,
                        flag.getType().getDefaultValue()
                );
                configRepository.save(config);
            }
        }
    }

    private FlagResponse toFlagResponse(Flag flag) {
        return new FlagResponse(
                flag.getId(),
                flag.getProjectId(),
                flag.getOrganizationId(),
                flag.getKey(),
                flag.getName(),
                flag.getDescription(),
                flag.getType(),
                flag.getCreatedAt(),
                flag.getUpdatedAt()
        );
    }

    private FlagEnvironmentConfigResponse toConfigResponse(FlagEnvironmentConfig config, String flagKey, String envKey) {
        List<TargetingRule> ruleList = List.of();
        if (config.getRules() != null && !config.getRules().isBlank()) {
            try {
                ruleList = objectMapper.readValue(config.getRules(), new TypeReference<>() {});
            } catch (Exception ignored) {
            }
        }

        return new FlagEnvironmentConfigResponse(
                config.getId(),
                config.getFlagId(),
                flagKey,
                config.getEnvironmentId(),
                envKey,
                config.isEnabled(),
                config.getValue(),
                ruleList,
                config.getVersion(),
                config.getCreatedAt(),
                config.getUpdatedAt()
        );
    }
}
