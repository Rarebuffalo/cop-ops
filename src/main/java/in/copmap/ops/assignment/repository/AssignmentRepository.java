package in.copmap.ops.assignment.repository;

import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.assignment.domain.AssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {

    List<Assignment> findByPatrol_Id(UUID patrolId);

    List<Assignment> findByPicket_Id(UUID picketId);

    List<Assignment> findByOfficer_Id(UUID officerId);

    Optional<Assignment> findByOfficer_IdAndPatrol_Id(UUID officerId, UUID patrolId);

    Optional<Assignment> findByOfficer_IdAndStatus(UUID officerId, AssignmentStatus status);

    @Query("""
           SELECT a FROM Assignment a
           WHERE a.status = 'ON_DUTY'
             AND (a.patrol.station.id = :stationId
                  OR a.picket.operation.station.id = :stationId)
           """)
    List<Assignment> findOnDutyByStation(@Param("stationId") UUID stationId);
}
