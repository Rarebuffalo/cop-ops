package in.copmap.ops.audit.repository;

import in.copmap.ops.audit.domain.AuditTrail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditTrailRepository extends JpaRepository<AuditTrail, Long> {
    List<AuditTrail> findByEntityTypeAndEntityIdOrderByTsDesc(String entityType, UUID entityId);
}
