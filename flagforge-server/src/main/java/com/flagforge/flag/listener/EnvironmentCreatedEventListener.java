package com.flagforge.flag.listener;

import com.flagforge.flag.service.FlagService;
import com.flagforge.project.event.EnvironmentCreatedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class EnvironmentCreatedEventListener {

    private final FlagService flagService;

    public EnvironmentCreatedEventListener(FlagService flagService) {
        this.flagService = flagService;
    }

    @EventListener
    public void onEnvironmentCreated(EnvironmentCreatedEvent event) {
        flagService.backfillForNewEnvironment(event.projectId(), event.environmentId(), event.organizationId());
    }
}
