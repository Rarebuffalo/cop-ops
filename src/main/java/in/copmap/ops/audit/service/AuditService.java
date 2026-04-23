package in.copmap.ops.audit.service;

import in.copmap.ops.audit.domain.AuditTrail;
import in.copmap.ops.audit.repository.AuditTrailRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * Records state changes asynchronously so that audit logging
 * never adds latency to the main request path.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditTrailRepository repository;

    @Async
    public void record(String entityType, UUID entityId, String action,
                       UUID actorId, Map<String, Object> oldValue, Map<String, Object> newValue) {
        AuditTrail trail = AuditTrail.builder()
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .oldValue(oldValue)
                .newValue(newValue)
                .build();
        repository.save(trail);
    }
}
