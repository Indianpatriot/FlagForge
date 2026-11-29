package com.flagforge.evaluation.web;

import com.flagforge.evaluation.dto.SdkEnvironmentSnapshot;
import com.flagforge.evaluation.dto.SdkEvaluationRequest;
import com.flagforge.evaluation.dto.SdkEvaluationResponse;
import com.flagforge.evaluation.service.EvaluationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sdk")
@PreAuthorize("hasRole('SDK_CLIENT')")
public class SdkEvaluationController {

    private final EvaluationService evaluationService;

    public SdkEvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    private UUID getEnvironmentId(HttpServletRequest request) {
        Object envIdAttr = request.getAttribute("FLAGFORGE_ENV_ID");
        if (envIdAttr instanceof UUID uuid) {
            return uuid;
        }
        throw new IllegalStateException("Environment ID not resolved in request attributes");
    }

    @PostMapping("/evaluate")
    public ResponseEntity<SdkEvaluationResponse> evaluate(
            HttpServletRequest request,
            @Valid @RequestBody SdkEvaluationRequest evaluationRequest
    ) {
        UUID envId = getEnvironmentId(request);
        SdkEvaluationResponse response = evaluationService.evaluate(envId, evaluationRequest);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/flags")
    public ResponseEntity<SdkEnvironmentSnapshot> getFlags(
            HttpServletRequest request,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatchHeader
    ) {
        UUID envId = getEnvironmentId(request);
        SdkEnvironmentSnapshot snapshot = evaluationService.getEnvironmentSnapshot(envId);

        String etag = "\"" + snapshot.version() + "\"";
        if (ifNoneMatchHeader != null && ifNoneMatchHeader.trim().equals(etag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).build();
        }

        return ResponseEntity.ok()
                .eTag(etag)
                .body(snapshot);
    }
}
