package in.copmap.ops.tracking.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Composite PK for the partitioned location_pings table.
 * The partition key (pinged_at) must be part of the PK.
 */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class LocationPingId implements Serializable {

    @Column(name = "id")
    private Long id;

    @Column(name = "pinged_at")
    private Instant pingedAt;
}
