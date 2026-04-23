package in.copmap.ops.alert.domain;

import in.copmap.ops.user.domain.Station;
import in.copmap.ops.user.domain.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "alerts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "operation_id")
    private UUID operationId;

    @Column(name = "patrol_id")
    private UUID patrolId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "station_id", nullable = false)
    private Station station;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "raised_by", nullable = false)
    private User raisedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertType type;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(nullable = false)
    @Builder.Default
    private String severity = "MEDIUM";

    @Column(nullable = false)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "raised_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant raisedAt = Instant.now();

    @Column(name = "resolved_at")
    private Instant resolvedAt;
}
