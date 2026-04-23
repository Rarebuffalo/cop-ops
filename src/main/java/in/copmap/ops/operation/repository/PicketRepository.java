package in.copmap.ops.operation.repository;

import in.copmap.ops.operation.domain.Picket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PicketRepository extends JpaRepository<Picket, UUID> {
    List<Picket> findByOperation_Id(UUID operationId);
}
