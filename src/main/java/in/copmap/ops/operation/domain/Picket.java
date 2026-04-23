package in.copmap.ops.operation.domain;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "pickets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Picket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "operation_id", nullable = false)
    private Operation operation;

    @Column(nullable = false)
    private String name;

    @Column(precision = 10, scale = 7)
    private BigDecimal lat;

    @Column(precision = 10, scale = 7)
    private BigDecimal lng;

    /**
     * Max number of officers that should be assigned to this picket.
     * Used for planning validation.
     */
    @Column(nullable = false)
    @Builder.Default
    private int capacity = 1;
}
