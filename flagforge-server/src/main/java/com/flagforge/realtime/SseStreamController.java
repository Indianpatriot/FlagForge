package com.flagforge.realtime;

import com.flagforge.evaluation.dto.SdkEnvironmentSnapshot;
import com.flagforge.evaluation.service.EvaluationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sdk")
@PreAuthorize("hasRole('SDK_CLIENT')")
public class SseStreamController {

    private final SseStreamManager streamManager;
    private final EvaluationService evaluationService;

    public SseStreamController(SseStreamManager streamManager, EvaluationService evaluationService) {
        this.streamManager = streamManager;
        this.evaluationService = evaluationService;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(HttpServletRequest request) {
        Object envIdAttr = request.getAttribute("FLAGFORGE_ENV_ID");
        if (!(envIdAttr instanceof UUID envId)) {
            throw new IllegalStateException("Environment ID not resolved");
        }

        SdkEnvironmentSnapshot snapshot = evaluationService.getEnvironmentSnapshot(envId);
        return streamManager.subscribe(envId, snapshot.version());
    }
}
