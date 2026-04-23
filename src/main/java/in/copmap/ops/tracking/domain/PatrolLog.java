package in.copmap.ops.tracking.domain;

import in.copmap.ops.assignment.domain.Assignment;
import in.copmap.ops.patrol.domain.Patrol;
import in.copmap.ops.patrol.domain.PatrolWaypoint;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Records when an officer physically checks in at a patrol waypoint.
 * is_valid = true  →  officer was within the waypoint's geofence radius
 * is_valid = false →  check-in accepted but GPS was outside the fence (flagged)
 */
@Entity
@Table(name = "patrol_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatrolLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patrol_id", nullable = false)
    private Patrol patrol;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "waypoint_id", nullable = false)
    private PatrolWaypoint waypoint;

    @Column(name = "logged_at", nullable = false)
    @Builder.Default
    private Instant loggedAt = Instant.now();

    @Column(precision = 10, scale = 7)
    private BigDecimal lat;

    @Column(precision = 10, scale = 7)
    private BigDecimal lng;

    @Column(name = "is_valid", nullable = false)
    @Builder.Default
    private boolean valid = false;

    @Column(columnDefinition = "TEXT")
    private String notes;
}
