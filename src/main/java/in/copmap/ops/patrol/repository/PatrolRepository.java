package in.copmap.ops.patrol.repository;

import in.copmap.ops.patrol.domain.Patrol;
import in.copmap.ops.patrol.domain.PatrolStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PatrolRepository extends JpaRepository<Patrol, UUID> {

    List<Patrol> findByStation_IdOrderByStartTimeDesc(UUID stationId);

    List<Patrol> findByStation_IdAndStatusOrderByStartTimeDesc(UUID stationId, PatrolStatus status);

    @Query("""
           SELECT p FROM Patrol p
           WHERE p.station.id = :stationId
             AND p.startTime >= :from
             AND p.startTime < :to
           ORDER BY p.startTime DESC
           """)
    List<Patrol> findByStationAndDateRange(
            @Param("stationId") UUID stationId,
            @Param("from") Instant from,
            @Param("to") Instant to);

    @Query("""
           SELECT p FROM Patrol p
           WHERE p.status = 'ACTIVE'
             AND p.station.id = :stationId
           """)
    List<Patrol> findActiveByStation(@Param("stationId") UUID stationId);
}
