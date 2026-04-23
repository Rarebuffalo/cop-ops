package in.copmap.ops.patrol.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "patrol_waypoints")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PatrolWaypoint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patrol_id", nullable = false)
    private Patrol patrol;

    @Column(name = "seq_no", nullable = false)
    private int seqNo;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal lat;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal lng;

    /**
     * Geofence radius in metres. An officer's check-in is considered
     * VALID only if their reported GPS position is within this radius
     * of the waypoint's centre coordinates.
     */
    @Column(name = "radius_m", nullable = false)
    @Builder.Default
    private int radiusM = 50;
}
