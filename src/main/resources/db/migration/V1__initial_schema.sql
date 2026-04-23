-- ============================================================
-- CopMap Operations – Full Database Schema (Flyway V1)
-- ============================================================

-- ── Extensions ───────────────────────────────────────────────
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ── Stations (Police Stations) ───────────────────────────────
CREATE TABLE stations (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(100) NOT NULL,
    district   VARCHAR(100),
    state      VARCHAR(100),
    lat        DECIMAL(10,7),
    lng        DECIMAL(10,7),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- ── Users (Officers of all ranks) ────────────────────────────
CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    badge_no      VARCHAR(20)  NOT NULL UNIQUE,
    full_name     VARCHAR(100) NOT NULL,
    phone         VARCHAR(15),
    email         VARCHAR(100) UNIQUE,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('OFFICER','SHO','SUPERVISOR','ADMIN')),
    station_id    UUID         REFERENCES stations(id) ON DELETE SET NULL,
    password_hash VARCHAR(255) NOT NULL,
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_users_badge  ON users(badge_no);
CREATE INDEX idx_users_station ON users(station_id);

-- ── Patrols ───────────────────────────────────────────────────
CREATE TABLE patrols (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    title       VARCHAR(200) NOT NULL,
    beat_name   VARCHAR(100),
    station_id  UUID         NOT NULL REFERENCES stations(id),
    planned_by  UUID         NOT NULL REFERENCES users(id),
    start_time  TIMESTAMPTZ  NOT NULL,
    end_time    TIMESTAMPTZ  NOT NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'PLANNED'
                    CHECK (status IN ('PLANNED','ACTIVE','COMPLETED','CANCELLED')),
    notes       TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_patrols_station ON patrols(station_id);
CREATE INDEX idx_patrols_status  ON patrols(status);

-- ── Patrol Waypoints (stops officers must physically visit) ───
CREATE TABLE patrol_waypoints (
    id        UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    patrol_id UUID         NOT NULL REFERENCES patrols(id) ON DELETE CASCADE,
    seq_no    INT          NOT NULL,
    name      VARCHAR(100) NOT NULL,
    lat       DECIMAL(10,7) NOT NULL,
    lng       DECIMAL(10,7) NOT NULL,
    radius_m  INT          NOT NULL DEFAULT 50,
    UNIQUE (patrol_id, seq_no)
);

-- ── Operations (Bandobast + Nakabandi unified) ────────────────
CREATE TABLE operations (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    type           VARCHAR(20)  NOT NULL CHECK (type IN ('BANDOBAST','NAKABANDI')),
    title          VARCHAR(200) NOT NULL,
    description    TEXT,
    location_name  VARCHAR(200),
    lat            DECIMAL(10,7),
    lng            DECIMAL(10,7),
    station_id     UUID         NOT NULL REFERENCES stations(id),
    planned_by     UUID         NOT NULL REFERENCES users(id),
    start_time     TIMESTAMPTZ  NOT NULL,
    end_time       TIMESTAMPTZ  NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'PLANNED'
                       CHECK (status IN ('PLANNED','ACTIVE','COMPLETED','CANCELLED')),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_operations_station ON operations(station_id);
CREATE INDEX idx_operations_status  ON operations(status);
CREATE INDEX idx_operations_type    ON operations(type);

-- ── Pickets (posts within a bandobast/nakabandi zone) ─────────
CREATE TABLE pickets (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID         NOT NULL REFERENCES operations(id) ON DELETE CASCADE,
    name         VARCHAR(100) NOT NULL,
    lat          DECIMAL(10,7),
    lng          DECIMAL(10,7),
    capacity     INT          NOT NULL DEFAULT 1
);
CREATE INDEX idx_pickets_operation ON pickets(operation_id);

-- ── Assignments (officer ↔ patrol OR officer ↔ picket) ────────
CREATE TABLE assignments (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    officer_id      UUID        NOT NULL REFERENCES users(id),
    patrol_id       UUID        REFERENCES patrols(id)  ON DELETE CASCADE,
    picket_id       UUID        REFERENCES pickets(id)  ON DELETE CASCADE,
    shift_start     TIMESTAMPTZ,
    shift_end       TIMESTAMPTZ,
    status          VARCHAR(20) NOT NULL DEFAULT 'ASSIGNED'
                        CHECK (status IN ('ASSIGNED','ON_DUTY','COMPLETED','ABSENT')),
    checked_in_at   TIMESTAMPTZ,
    checked_out_at  TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_single_ref CHECK (
        (patrol_id IS NOT NULL AND picket_id IS NULL) OR
        (patrol_id IS NULL     AND picket_id IS NOT NULL)
    )
);
CREATE INDEX idx_assignments_officer ON assignments(officer_id);
CREATE INDEX idx_assignments_patrol  ON assignments(patrol_id);
CREATE INDEX idx_assignments_picket  ON assignments(picket_id);

-- ── Patrol Logs (officer check-ins at waypoints) ──────────────
CREATE TABLE patrol_logs (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    patrol_id     UUID        NOT NULL REFERENCES patrols(id),
    assignment_id UUID        NOT NULL REFERENCES assignments(id),
    waypoint_id   UUID        NOT NULL REFERENCES patrol_waypoints(id),
    logged_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    lat           DECIMAL(10,7),
    lng           DECIMAL(10,7),
    is_valid      BOOLEAN     NOT NULL DEFAULT FALSE,
    notes         TEXT
);
CREATE INDEX idx_patrol_logs_patrol ON patrol_logs(patrol_id);
CREATE INDEX idx_patrol_logs_assignment ON patrol_logs(assignment_id);

-- ── Location Pings (high-frequency live tracking) ─────────────
-- Partitioned by month for scalability
CREATE TABLE location_pings (
    id           BIGSERIAL,
    officer_id   UUID        NOT NULL REFERENCES users(id),
    lat          DECIMAL(10,7) NOT NULL,
    lng          DECIMAL(10,7) NOT NULL,
    accuracy_m   FLOAT,
    pinged_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    operation_id UUID,
    patrol_id    UUID,
    PRIMARY KEY (id, pinged_at)
) PARTITION BY RANGE (pinged_at);

-- Create initial partitions (current + next 2 months)
CREATE TABLE location_pings_2026_04 PARTITION OF location_pings
    FOR VALUES FROM ('2026-04-01') TO ('2026-05-01');
CREATE TABLE location_pings_2026_05 PARTITION OF location_pings
    FOR VALUES FROM ('2026-05-01') TO ('2026-06-01');
CREATE TABLE location_pings_2026_06 PARTITION OF location_pings
    FOR VALUES FROM ('2026-06-01') TO ('2026-07-01');

CREATE INDEX idx_location_pings_officer ON location_pings(officer_id, pinged_at DESC);

-- ── Alerts ─────────────────────────────────────────────────────
CREATE TABLE alerts (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID        REFERENCES operations(id),
    patrol_id    UUID        REFERENCES patrols(id),
    station_id   UUID        NOT NULL REFERENCES stations(id),
    raised_by    UUID        NOT NULL REFERENCES users(id),
    type         VARCHAR(50) NOT NULL
                     CHECK (type IN ('SOS','SUSPICIOUS_ACTIVITY','CROWD_SURGE',
                                     'VEHICLE_FLAGGED','OFFICER_OVERDUE','OTHER')),
    message      TEXT,
    severity     VARCHAR(10) NOT NULL DEFAULT 'MEDIUM'
                     CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    status       VARCHAR(20) NOT NULL DEFAULT 'OPEN'
                     CHECK (status IN ('OPEN','ACKNOWLEDGED','RESOLVED')),
    raised_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    resolved_at  TIMESTAMPTZ
);
CREATE INDEX idx_alerts_station  ON alerts(station_id, raised_at DESC);
CREATE INDEX idx_alerts_status   ON alerts(status);

-- ── Audit Trail ───────────────────────────────────────────────
CREATE TABLE audit_trail (
    id          BIGSERIAL   PRIMARY KEY,
    entity_type VARCHAR(50) NOT NULL,
    entity_id   UUID        NOT NULL,
    action      VARCHAR(50) NOT NULL,
    actor_id    UUID        REFERENCES users(id),
    old_value   JSONB,
    new_value   JSONB,
    ts          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_entity ON audit_trail(entity_type, entity_id);
CREATE INDEX idx_audit_ts     ON audit_trail(ts DESC);

-- ── Nakabandi Vehicle Logs ────────────────────────────────────
CREATE TABLE nakabandi_vehicle_logs (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    operation_id UUID        NOT NULL REFERENCES operations(id),
    officer_id   UUID        NOT NULL REFERENCES users(id),
    vehicle_no   VARCHAR(20) NOT NULL,
    vehicle_type VARCHAR(50),
    outcome      VARCHAR(20) NOT NULL DEFAULT 'CLEARED'
                     CHECK (outcome IN ('CLEARED','DETAINED','FINED','FLAGGED')),
    remarks      TEXT,
    logged_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_vehicle_logs_op ON nakabandi_vehicle_logs(operation_id);
