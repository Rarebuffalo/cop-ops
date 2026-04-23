package in.copmap.ops.user.domain;

/**
 * Roles in the CopMap system.
 *
 * OFFICER    – field-level; executes assigned duties
 * SHO        – Station House Officer; plans and assigns at station level
 * SUPERVISOR – DSP/SP; cross-station monitoring and reporting (read-heavy)
 * ADMIN      – system administrator; manages users and stations
 */
public enum Role {
    OFFICER,
    SHO,
    SUPERVISOR,
    ADMIN
}
