package in.copmap.ops.tracking.repository;

import in.copmap.ops.tracking.domain.PatrolLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PatrolLogRepository extends JpaRepository<PatrolLog, UUID> {

    List<PatrolLog> findByPatrol_IdOrderByLoggedAtDesc(UUID patrolId);

    List<PatrolLog> findByAssignment_IdOrderByLoggedAtAsc(UUID assignmentId);

    @Query("""
           SELECT pl FROM PatrolLog pl
           WHERE pl.patrol.id = :patrolId
             AND pl.waypoint.id = :waypointId
           ORDER BY pl.loggedAt DESC
           """)
    List<PatrolLog> findByPatrolAndWaypoint(
            @Param("patrolId") UUID patrolId,
            @Param("waypointId") UUID waypointId);
}
