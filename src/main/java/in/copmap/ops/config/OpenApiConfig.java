package in.copmap.ops.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Contact;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "CopMap Operations API",
        version = "1.0.0",
        description = """
            Backend API for CopMap police operations management system.
            
            Supports two core workflows:
            1. **Patrolling** — Beat-based patrol planning, officer assignment, waypoint check-ins, and live GPS tracking
            2. **Bandobast / Nakabandi** — Event-based deployment planning, picket management, and real-time monitoring
            
            All endpoints (except /api/auth/login and /api/auth/refresh) require a Bearer JWT token.
            """,
        contact = @Contact(name = "CopMap", email = "hr@copmap.in")
    ),
    servers = {
        @Server(url = "http://localhost:8080", description = "Local Development"),
        @Server(url = "https://api.copmap.in", description = "Production")
    }
)
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    description = "Enter your JWT access token from POST /api/auth/login"
)
public class OpenApiConfig {
    // Springdoc auto-scans controllers; this class just customises the global metadata
}
