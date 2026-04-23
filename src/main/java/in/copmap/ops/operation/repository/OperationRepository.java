package in.copmap.ops.operation.repository;

import in.copmap.ops.operation.domain.Operation;
import in.copmap.ops.operation.domain.OperationStatus;
import in.copmap.ops.operation.domain.OperationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OperationRepository extends JpaRepository<Operation, UUID> {

    List<Operation> findByStation_IdOrderByStartTimeDesc(UUID stationId);

    List<Operation> findByStation_IdAndTypeOrderByStartTimeDesc(UUID stationId, OperationType type);

    List<Operation> findByStation_IdAndStatusOrderByStartTimeDesc(UUID stationId, OperationStatus status);

    List<Operation> findByStation_IdAndTypeAndStatusOrderByStartTimeDesc(
            UUID stationId, OperationType type, OperationStatus status);
}
