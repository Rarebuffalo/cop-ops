package in.copmap.ops.alert.repository;

import in.copmap.ops.alert.domain.Alert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AlertRepository extends JpaRepository<Alert, UUID> {

    List<Alert> findByStation_IdOrderByRaisedAtDesc(UUID stationId);

    List<Alert> findByStation_IdAndStatusOrderByRaisedAtDesc(UUID stationId, String status);

    List<Alert> findByOperationIdOrderByRaisedAtDesc(UUID operationId);

    List<Alert> findByPatrolIdOrderByRaisedAtDesc(UUID patrolId);
}
