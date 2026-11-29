package com.flagforge.audit.listener;

import com.flagforge.audit.domain.AuditLog;
import com.flagforge.audit.event.AuditEvent;
import com.flagforge.audit.repository.AuditLogRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class AuditEventListener {

    private final AuditLogRepository auditLogRepository;

    public AuditEventListener(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @EventListener
    public void onAuditEvent(AuditEvent event) {
        AuditLog log = new AuditLog(
                event.organizationId(),
                event.projectId(),
                event.actorUserId() != null ? event.actorUserId() : "system",
                event.action(),
                event.entityType(),
                event.entityId(),
                event.beforeJson(),
                event.afterJson()
        );
        auditLogRepository.save(log);
    }
}
