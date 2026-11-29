package com.flagforge.evaluation.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagforge.common.cache.CacheService;
import com.flagforge.common.error.ResourceNotFoundException;
import com.flagforge.evaluation.dto.SdkEnvironmentSnapshot;
import com.flagforge.evaluation.dto.SdkEvaluationRequest;
import com.flagforge.evaluation.dto.SdkEvaluationResponse;
import com.flagforge.evaluation.engine.RuleEvaluator;
import com.flagforge.evaluation.model.EvaluationContext;
import com.flagforge.evaluation.model.EvaluationResult;
import com.flagforge.evaluation.model.TargetingRule;
import com.flagforge.flag.domain.Flag;
import com.flagforge.flag.domain.FlagEnvironmentConfig;
import com.flagforge.flag.repository.FlagEnvironmentConfigRepository;
import com.flagforge.flag.repository.FlagRepository;
import com.flagforge.project.domain.Environment;
import com.flagforge.project.repository.EnvironmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class EvaluationService {

    private final EnvironmentRepository environmentRepository;
    private final FlagRepository flagRepository;
    private final FlagEnvironmentConfigRepository configRepository;
    private final CacheService cacheService;
    private final RuleEvaluator ruleEvaluator = new RuleEvaluator();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EvaluationService(EnvironmentRepository environmentRepository,
                             FlagRepository flagRepository,
                             FlagEnvironmentConfigRepository configRepository,
                             CacheService cacheService) {
        this.environmentRepository = environmentRepository;
        this.flagRepository = flagRepository;
        this.configRepository = configRepository;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public SdkEvaluationResponse evaluate(UUID environmentId, SdkEvaluationRequest request) {
        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment not found"));

        Flag flag = flagRepository.findByProjectIdAndOrganizationIdAndKey(
                env.getProjectId(), env.getOrganizationId(), request.flagKey()
        ).orElseThrow(() -> new ResourceNotFoundException("Flag '" + request.flagKey() + "' not found"));

        FlagEnvironmentConfig config = configRepository.findByFlagIdAndEnvironmentIdAndOrganizationId(
                flag.getId(), env.getId(), env.getOrganizationId()
        ).orElseThrow(() -> new ResourceNotFoundException("Flag config not found"));

        List<TargetingRule> rules = List.of();
        if (config.getRules() != null && !config.getRules().isBlank()) {
            try {
                rules = objectMapper.readValue(config.getRules(), new TypeReference<>() {});
            } catch (Exception ignored) {
            }
        }

        EvaluationContext context = EvaluationContext.of(
                request.userKey(),
                request.context()
        );

        EvaluationResult result = ruleEvaluator.evaluate(
                flag.getKey(),
                config.isEnabled(),
                config.getValue(),
                flag.getType().getDefaultValue(),
                rules,
                context
        );

        return SdkEvaluationResponse.from(result, flag.getType());
    }

    @Transactional(readOnly = true)
    public SdkEnvironmentSnapshot getEnvironmentSnapshot(UUID environmentId) {
        String cacheKey = "flagforge:snapshot:" + environmentId;
        Optional<SdkEnvironmentSnapshot> cached = cacheService.get(cacheKey, SdkEnvironmentSnapshot.class);
        if (cached.isPresent()) {
            return cached.get();
        }

        Environment env = environmentRepository.findById(environmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Environment not found"));

        List<Flag> flags = flagRepository.findAllByProjectIdAndOrganizationId(env.getProjectId(), env.getOrganizationId());
        List<FlagEnvironmentConfig> configs = configRepository.findAllByEnvironmentIdAndOrganizationId(env.getId(), env.getOrganizationId());

        Map<UUID, FlagEnvironmentConfig> configMap = new HashMap<>();
        long maxVersion = 0;
        for (FlagEnvironmentConfig c : configs) {
            configMap.put(c.getFlagId(), c);
            if (c.getVersion() != null && c.getVersion() > maxVersion) {
                maxVersion = c.getVersion();
            }
        }

        Map<String, SdkEnvironmentSnapshot.SdkFlagConfig> flagMap = new HashMap<>();
        for (Flag f : flags) {
            FlagEnvironmentConfig cfg = configMap.get(f.getId());
            boolean enabled = cfg != null && cfg.isEnabled();
            String defaultVal = cfg != null ? cfg.getValue() : f.getType().getDefaultValue();
            List<TargetingRule> rules = List.of();
            if (cfg != null && cfg.getRules() != null && !cfg.getRules().isBlank()) {
                try {
                    rules = objectMapper.readValue(cfg.getRules(), new TypeReference<>() {});
                } catch (Exception ignored) {
                }
            }

            flagMap.put(f.getKey(), new SdkEnvironmentSnapshot.SdkFlagConfig(
                    f.getKey(),
                    f.getType(),
                    enabled,
                    defaultVal,
                    rules
            ));
        }

        SdkEnvironmentSnapshot snapshot = new SdkEnvironmentSnapshot(env.getKey(), maxVersion, flagMap);
        cacheService.put(cacheKey, snapshot, java.time.Duration.ofMinutes(5));
        return snapshot;
    }
}
