package in.copmap.ops.tracking.domain;

import in.copmap.ops.user.domain.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Stores a GPS ping sent by an officer every ~30 seconds.
 * The table is partitioned by month in PostgreSQL for scalability.
 * The most recent ping is ALSO cached in Redis under key:
 *   location:{officerId}
 * so the live-map dashboard reads from Redis (fast) not from DB.
 */
@Entity
@Table(name = "location_pings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationPing {

    @EmbeddedId
    private LocationPingId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "officer_id", nullable = false, insertable = false, updatable = false)
    private User officer;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal lat;

    @Column(nullable = false, precision = 10, scale = 7)
    private BigDecimal lng;

    @Column(name = "accuracy_m")
    private Float accuracyM;

    @Column(name = "operation_id")
    private UUID operationId;

    @Column(name = "patrol_id")
    private UUID patrolId;
}
