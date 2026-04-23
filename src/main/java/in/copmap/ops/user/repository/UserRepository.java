package in.copmap.ops.user.repository;

import in.copmap.ops.user.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByBadgeNo(String badgeNo);
    Optional<User> findByEmail(String email);
    boolean existsByBadgeNo(String badgeNo);
    boolean existsByEmail(String email);
}
