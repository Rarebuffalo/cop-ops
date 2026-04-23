package in.copmap.ops.user.repository;

import in.copmap.ops.user.domain.Station;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StationRepository extends JpaRepository<Station, UUID> {
}
