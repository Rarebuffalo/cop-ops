package in.copmap.ops.config;

import in.copmap.ops.user.domain.Role;
import in.copmap.ops.user.domain.Station;
import in.copmap.ops.user.domain.User;
import in.copmap.ops.user.repository.StationRepository;
import in.copmap.ops.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

/**
 * Seeds initial data so evaluators can test immediately without manual setup.
 *
 * Seeded users:
 *   admin    / admin@123    (ADMIN)
 *   sho001   / sho@123      (SHO   — Delhi Police HQ)
 *   off001   / officer@123  (OFFICER — Delhi Police HQ)
 *   off002   / officer@123  (OFFICER — Delhi Police HQ)
 *   sup001   / super@123    (SUPERVISOR)
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class DataInitializer {

    private final UserRepository    userRepository;
    private final StationRepository stationRepository;
    private final PasswordEncoder   passwordEncoder;

    @Bean
    ApplicationRunner seedData() {
        return args -> {
            if (userRepository.existsByBadgeNo("ADMIN001")) {
                log.info("Seed data already exists, skipping");
                return;
            }

            // ── Station ────────────────────────────────────────
            Station station = stationRepository.save(Station.builder()
                    .name("Delhi Police HQ")
                    .district("Central Delhi")
                    .state("Delhi")
                    .lat(new BigDecimal("28.6315"))
                    .lng(new BigDecimal("77.2167"))
                    .build());

            Station station2 = stationRepository.save(Station.builder()
                    .name("Connaught Place Police Station")
                    .district("Central Delhi")
                    .state("Delhi")
                    .lat(new BigDecimal("28.6329"))
                    .lng(new BigDecimal("77.2195"))
                    .build());

            // ── Admin ──────────────────────────────────────────
            userRepository.save(User.builder()
                    .badgeNo("ADMIN001")
                    .fullName("System Administrator")
                    .email("admin@copmap.in")
                    .role(Role.ADMIN)
                    .station(station)
                    .passwordHash(passwordEncoder.encode("admin@123"))
                    .build());

            // ── SHO ───────────────────────────────────────────
            userRepository.save(User.builder()
                    .badgeNo("SHO001")
                    .fullName("Inspector Rajesh Kumar")
                    .phone("9876543210")
                    .email("rajesh.kumar@copmap.in")
                    .role(Role.SHO)
                    .station(station)
                    .passwordHash(passwordEncoder.encode("sho@123"))
                    .build());

            // ── Officers ──────────────────────────────────────
            userRepository.save(User.builder()
                    .badgeNo("OFF001")
                    .fullName("Constable Amit Singh")
                    .phone("9876543211")
                    .role(Role.OFFICER)
                    .station(station)
                    .passwordHash(passwordEncoder.encode("officer@123"))
                    .build());

            userRepository.save(User.builder()
                    .badgeNo("OFF002")
                    .fullName("Constable Priya Sharma")
                    .phone("9876543212")
                    .role(Role.OFFICER)
                    .station(station)
                    .passwordHash(passwordEncoder.encode("officer@123"))
                    .build());

            userRepository.save(User.builder()
                    .badgeNo("OFF003")
                    .fullName("Head Constable Suresh Yadav")
                    .phone("9876543213")
                    .role(Role.OFFICER)
                    .station(station2)
                    .passwordHash(passwordEncoder.encode("officer@123"))
                    .build());

            // ── Supervisor ────────────────────────────────────
            userRepository.save(User.builder()
                    .badgeNo("SUP001")
                    .fullName("DSP Meena Patel")
                    .phone("9876543214")
                    .email("meena.patel@copmap.in")
                    .role(Role.SUPERVISOR)
                    .station(station)
                    .passwordHash(passwordEncoder.encode("super@123"))
                    .build());

            log.info("✅ Seed data created successfully");
            log.info("   Admin   → badge: ADMIN001 / pass: admin@123");
            log.info("   SHO     → badge: SHO001   / pass: sho@123");
            log.info("   Officer → badge: OFF001    / pass: officer@123");
            log.info("   Officer → badge: OFF002    / pass: officer@123");
            log.info("   Supvsr  → badge: SUP001    / pass: super@123");
        };
    }
}
