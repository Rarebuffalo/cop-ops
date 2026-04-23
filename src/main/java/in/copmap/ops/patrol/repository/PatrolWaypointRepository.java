package in.copmap.ops.patrol.repository;

import in.copmap.ops.patrol.domain.PatrolWaypoint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PatrolWaypointRepository extends JpaRepository<PatrolWaypoint, UUID> {
    List<PatrolWaypoint> findByPatrol_IdOrderBySeqNoAsc(UUID patrolId);
}
