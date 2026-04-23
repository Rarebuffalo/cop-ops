# CopMap Operations Backend

> **Backend Engineering Screening Task** — Police Patrolling & Bandobast/Nakabandi Operations Management System

---

## Problem Understanding

### What is Patrolling?
Patrolling is the **continuous, area-based** routine police activity where officers are assigned specific geographic zones called **beats**. A beat officer walks or drives the beat at regular intervals, visiting predefined **waypoints** (physical landmarks like markets, intersections, hospitals). The Station House Officer (SHO) plans the beats, assigns officers to shifts, and monitors compliance. GPS-based check-ins at waypoints replace manual entry registers.

### What is Bandobast?
Bandobast is a **large-scale, event-driven deployment** for specific occasions — festivals (Ganesh Visarjan, Eid, Diwali), political rallies, VIP movements, IPL matches. The area is divided into **pickets** (posts), each staffed by 1–5 officers. An Incident Controller coordinates all pickets. Unlike patrolling, officers stay at their assigned picket rather than moving continuously.

### What is Nakabandi?
Nakabandi (roadblock/checkpost) is a **targeted tactical operation** to intercept suspects and check vehicles at key road junctions. Officers are stationed at checkpost locations. Each stopped vehicle can be logged with outcome (cleared/detained/fined/flagged). We model it as a sub-type of Bandobast since 80% of the data model is identical.

### Who Does What?

| Actor | Role Code | Responsibilities |
|---|---|---|
| Constable / HC | `OFFICER` | Executes duty, sends GPS pings, checks in at waypoints/pickets |
| Station House Officer | `SHO` | Plans patrols/operations, assigns officers, closes/reports |
| DSP / SP | `SUPERVISOR` | Cross-station monitoring, reads reports, no write access |
| System Admin | `ADMIN` | Manages users, stations, all admin operations |

---

## Architecture

### System Overview

```
[Mobile App / Web Frontend]
         │
         ▼ HTTP (REST + WebSocket)
┌────────────────────────────────────────────────────────────┐
│              Spring Boot 3.2 — Port 8080                   │
│                                                            │
│  /api/auth/*      → AuthController                         │
│  /api/patrols/*   → PatrolController                       │
│  /api/operations/*→ OperationController                    │
│  /api/tracking/*  → TrackingController                     │
│  /api/alerts/*    → AlertController                        │
│  /api/reports/*   → ReportController                       │
│  /ws              → WebSocket STOMP endpoint               │
│                                                            │
│  [JWT Security Filter] → [Spring Method Security]          │
│  [GlobalExceptionHandler] → RFC 9457 ProblemDetail         │
│  [Scheduled Broadcaster] → every 5s via @Scheduled         │
└────────────────┬─────────────────┬─────────────────────────┘
                 │                 │
          [PostgreSQL 15]        [Redis 7]
          (primary store)        (cache + pub/sub)
          - Partitioned          - location:{officerId} → JSON
            location_pings       - refresh:{userId} → token
          - JSONB audit trail    - TTL 90s for locations
                                 - TTL 7d for refresh tokens
```

### Service Boundaries (Modular Monolith)

The code is organized in package-level service boundaries that directly mirror a microservice architecture. Each package is self-contained with its own domain, repository, service, controller, and DTOs:

```
in.copmap.ops/
├── auth/         ← JWT auth, login/refresh/logout
├── user/         ← User + Station entities and repos
├── patrol/       ← Patrol planning and execution
├── operation/    ← Bandobast / Nakabandi management
├── assignment/   ← Officer ↔ duty assignments
├── tracking/     ← GPS pings, waypoint check-ins, live map
├── alert/        ← Alert lifecycle (raise/ack/resolve)
├── report/       ← PDF generation
├── audit/        ← Immutable audit trail
└── config/       ← Security, Redis, WebSocket, OpenAPI
```

> **Why Modular Monolith?** A full microservice setup requires service discovery (Eureka), distributed tracing, inter-service JWT propagation, and separate databases — significant infrastructure overhead with no benefit at this scale. The package structure is identical to what you'd extract into services, making migration straightforward.

### Real-Time Data Flow

```
Officer App  ──POST /api/tracking/ping──▶  Spring Boot
(every 30s)                                     │
                                    ├──▶ Postgres (persist)
                                    └──▶ Redis SET location:{id} TTL=90s

Supervisor Browser  ──WS /ws──▶  STOMP subscription:
                                   /topic/locations
                                   /topic/station/{id}/alerts

@Scheduled (every 5s):
  Redis KEYS location:* → MGET all → broadcast to /topic/locations

Alert raised:
  alertService.raise() → save to DB → messagingTemplate.convertAndSend()
                                       → immediate push to /topic/station/{id}/alerts
```

---

## Database Schema

### ER Diagram

```
stations ──< users
          ──< patrols ──< patrol_waypoints
          │            ──< patrol_logs
          ──< operations ──< pickets
                              │
assignments (officer ↔ patrol | picket)
           ──< patrol_logs

location_pings (partitioned by month)
alerts (operation_id? | patrol_id? + station_id)
audit_trail (entity_type, entity_id, old_value JSONB, new_value JSONB)
nakabandi_vehicle_logs (operation_id + vehicle_no + outcome)
```

### Key Design Decisions

1. **Single `assignments` table** for both patrol and picket — a DB CHECK constraint enforces only one FK is set. Clean, no inheritance complexity.

2. **`location_pings` partitioned by month** — high-frequency data (potentially millions of rows/month per active fleet). Partitioning allows cheap old-data deletion without vacuum overhead.

3. **`audit_trail` with JSONB** — stores before/after snapshots of every state change. Full accountability, supports "who changed what and when" queries.

4. **`operations` with type discriminator** — BANDOBAST and NAKABANDI share 95% of their data model. One table, one API, two behaviors. Avoids duplicate table maintenance.

---

## Redis Usage

| Use Case | Key Pattern | TTL | Rationale |
|---|---|---|---|
| Active officer location | `location:{officerId}` | 90 seconds | Live map reads 100 officers @ 5s = 1,200 reads/min; Redis makes each read ~1ms |
| JWT refresh tokens | `refresh:{userId}` | 7 days | Instant revocation on logout without a DB call |
| Rate limiting (future) | `ratelimit:{ip}` | 1 min | Brute-force protection on /auth/login |

If an officer's `location:` key expires (TTL 90s with no ping), the supervisor's dashboard shows them as "out of contact" — this is how we detect stale/offline officers without polling the DB.

---

## WebSocket

**Connection:** `ws://localhost:8080/ws` (SockJS fallback available)

**Subscribe to:**
| Topic | Content | Who subscribes |
|---|---|---|
| `/topic/locations` | `List<OfficerLocation>` broadcast every 5s | Supervisor dashboard |
| `/topic/station/{stationId}/alerts` | `AlertResponse` on raise | Supervisor for that station |

```javascript
// Frontend example
const socket = new SockJS('http://localhost:8080/ws');
const stompClient = Stomp.over(socket);

stompClient.connect({'Authorization': 'Bearer ' + token}, () => {
    // Subscribe to live locations
    stompClient.subscribe('/topic/locations', (msg) => {
        const officers = JSON.parse(msg.body);
        // Update map markers
    });

    // Subscribe to station alerts
    stompClient.subscribe('/topic/station/' + stationId + '/alerts', (msg) => {
        const alert = JSON.parse(msg.body);
        showAlertNotification(alert);
    });
});
```

---

## Quick Start

### Prerequisites
- Docker ≥ 24.0
- Docker Compose ≥ 2.0

### Run with Docker Compose

```bash
# 1. Clone / navigate to project
cd backend-screening

# 2. Copy environment file
cp .env.example .env

# 3. Start all services (PostgreSQL + Redis + Spring Boot)
docker compose up -d

# 4. Wait ~60 seconds for services to start
docker compose logs -f app

# 5. Access the API
# Swagger UI:    http://localhost:8080/swagger-ui.html
# Health check:  http://localhost:8080/actuator/health
# API docs JSON: http://localhost:8080/api-docs
```

### Run Locally (without Docker)

```bash
# Prerequisites: Java 17, PostgreSQL 15, Redis 7

# 1. Start PostgreSQL and Redis
# 2. Create database: createdb copmap

# 3. Set environment variables
export DB_URL=jdbc:postgresql://localhost:5432/copmap
export DB_USER=copmap
export DB_PASS=copmap
export REDIS_HOST=localhost

# 4. Build and run
mvn spring-boot:run
```

### Run Tests
```bash
mvn test
```

---

## 👤 Seeded Test Users

After startup, these users are available immediately:

| Badge No | Password | Role | Station |
|---|---|---|---|
| `ADMIN001` | `admin@123` | ADMIN | Delhi Police HQ |
| `SHO001` | `sho@123` | SHO | Delhi Police HQ |
| `OFF001` | `officer@123` | OFFICER | Delhi Police HQ |
| `OFF002` | `officer@123` | OFFICER | Delhi Police HQ |
| `OFF003` | `officer@123` | OFFICER | CP Station |
| `SUP001` | `super@123` | SUPERVISOR | Delhi Police HQ |

---

## Key API Flows

### Flow 1: SHO Creates & Manages a Patrol

```bash
# Step 1: Login as SHO
POST /api/auth/login
{ "badgeNo": "SHO001", "password": "sho@123" }
→ { "accessToken": "...", "user": { "stationName": "Delhi Police HQ", ... } }

# Step 2: Create patrol with waypoints
POST /api/patrols
Authorization: Bearer {token}
{
  "title": "Connaught Place Night Patrol",
  "beatName": "CP Beat 3",
  "stationId": "{stationId}",
  "startTime": "2026-04-22T19:00:00Z",
  "endTime": "2026-04-23T01:00:00Z",
  "waypoints": [
    { "name": "Inner Circle Gate 1", "lat": 28.6328, "lng": 77.2195, "radiusM": 50 },
    { "name": "Block A Police Booth", "lat": 28.6340, "lng": 77.2210, "radiusM": 50 }
  ]
}

# Step 3: Assign officers
POST /api/patrols/{patrolId}/assign
{ "assignments": [{ "officerId": "{OFF001_id}", "shiftStart": "...", "shiftEnd": "..." }] }

# Step 4: Activate patrol
POST /api/patrols/{patrolId}/activate

# Step 5: Download PDF report
GET /api/reports/patrols/{patrolId}
```

### Flow 2: Officer Checks In at Waypoints

```bash
# Step 1: Login as Officer
POST /api/auth/login
{ "badgeNo": "OFF001", "password": "officer@123" }

# Step 2: Check in to assignment
POST /api/tracking/checkin/{assignmentId}

# Step 3: Send GPS ping every 30s
POST /api/tracking/ping
{ "lat": 28.6330, "lng": 77.2197, "patrolId": "{id}" }

# Step 4: Check in at waypoint (geofence validated)
POST /api/tracking/waypoint-checkin
{ "waypointId": "{wpId}", "lat": 28.6328, "lng": 77.2195 }
→ { "isValid": true, "distanceM": 12, "message": "Check-in valid ✓" }

# Step 5: Raise SOS if needed
POST /api/alerts
{ "type": "SOS", "severity": "CRITICAL", "stationId": "...", "patrolId": "..." }
→ Immediately pushed to supervisor's WebSocket
```

---

## API Reference

| Method | Endpoint | Role | Description |
|---|---|---|---|
| POST | `/api/auth/login` | Public | Login with badge number |
| POST | `/api/auth/refresh` | Public | Refresh access token |
| POST | `/api/auth/logout` | Any | Invalidate session |
| GET | `/api/auth/me` | Any | Current user info |
| POST | `/api/patrols` | SHO/ADMIN | Create patrol plan |
| GET | `/api/patrols?stationId=&status=` | Any | List patrols |
| GET | `/api/patrols/{id}` | Any | Patrol detail |
| POST | `/api/patrols/{id}/assign` | SHO/ADMIN | Assign officers |
| POST | `/api/patrols/{id}/activate` | SHO/ADMIN | Activate patrol |
| POST | `/api/patrols/{id}/close` | SHO/ADMIN | Close patrol |
| POST | `/api/operations` | SHO/ADMIN | Create Bandobast/Nakabandi |
| GET | `/api/operations?stationId=&type=&status=` | Any | List operations |
| POST | `/api/operations/{id}/pickets` | SHO/ADMIN | Add picket |
| POST | `/api/operations/{id}/assign` | SHO/ADMIN | Assign to pickets |
| POST | `/api/operations/{id}/activate` | SHO/ADMIN | Activate operation |
| POST | `/api/operations/{id}/close` | SHO/ADMIN | Close operation |
| POST | `/api/tracking/ping` | OFFICER | Send GPS location |
| POST | `/api/tracking/waypoint-checkin` | OFFICER | Check in at waypoint |
| POST | `/api/tracking/checkin/{id}` | OFFICER | Start duty |
| POST | `/api/tracking/checkout/{id}` | OFFICER | End duty |
| POST | `/api/alerts` | Any | Raise alert |
| GET | `/api/alerts?stationId=&status=` | SHO+ | List alerts |
| PUT | `/api/alerts/{id}/acknowledge` | SHO+ | Acknowledge alert |
| PUT | `/api/alerts/{id}/resolve` | SHO+ | Resolve alert |
| GET | `/api/reports/patrols/{id}` | SHO+ | Download patrol PDF |
| GET | `/api/reports/operations/{id}` | SHO+ | Download operation PDF |

---

## Trade-offs

### Implemented
- ✅ Full JWT auth with refresh token rotation
- ✅ Role-based access control (4 roles)
- ✅ Patrol module with waypoints and geofence check-in
- ✅ Operation module (Bandobast + Nakabandi unified)
- ✅ Live GPS tracking (HTTP ping → Redis cache)
- ✅ WebSocket live location broadcast (5s interval)
- ✅ Real-time alert push via WebSocket
- ✅ PDF reports (iText 8)
- ✅ Async audit trail (JSONB snapshots)
- ✅ Partitioned location_pings table (scalable)
- ✅ Nakabandi vehicle log table
- ✅ Seed data for immediate testing
- ✅ Docker + docker-compose with health checks

### Skipped (with reasoning)
-  **FCM/WhatsApp notifications** — Architectural hook is there (AlertService), but actual channel requires Firebase SDK setup. Logged via `log.warn()` as mock.
-  **TimescaleDB** — Used Postgres table partitioning which gives 80% of the benefit without adding a new database engine.
-  **API Gateway** — Modular monolith serves the demo scope cleanly. Package boundaries mirror microservice split exactly.
-  **Frontend** — Task is backend-only. Swagger UI serves as interactive API explorer.
-  **Multi-district hierarchy** — Kept single-station scope; easily extensible by adding a `districts` table and SUPERVISOR filter.

---

## Project Structure

```
backend-screening/
├── src/main/java/in/copmap/ops/
│   ├── CopMapApplication.java
│   ├── config/           (Security, Redis, WebSocket, OpenAPI, DataInitializer)
│   ├── auth/             (JWT util, filter, service, controller, DTOs)
│   ├── user/             (User, Station, repositories)
│   ├── patrol/           (Patrol, Waypoint, service, controller, DTOs)
│   ├── operation/        (Operation, Picket, service, controller, DTOs)
│   ├── assignment/       (Assignment entity, repository)
│   ├── tracking/         (LocationPing, PatrolLog, TrackingService, WebSocket scheduler)
│   ├── alert/            (Alert, AlertService, controller)
│   ├── report/           (ReportService using iText 8)
│   ├── audit/            (AuditTrail, async AuditService)
│   └── common/           (GlobalExceptionHandler)
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/V1__initial_schema.sql
├── src/test/
│   └── (Geofence unit tests + context load test)
├── Dockerfile            (Multi-stage, non-root user)
├── docker-compose.yml    (Postgres 15 + Redis 7 + App)
├── .env.example
└── pom.xml
```

---

## Tech Stack

| Layer | Technology | Version |
|---|---|---|
| Language | Java | 17 (LTS) |
| Framework | Spring Boot | 3.2.5 |
| Database | PostgreSQL | 15 |
| Cache/PubSub | Redis | 7 |
| ORM | Spring Data JPA / Hibernate | 6.x |
| Migrations | Flyway | 10.x |
| Auth | Spring Security + JJWT | 0.12.5 |
| WebSocket | Spring WebSocket + STOMP | — |
| PDF | iText 8 | 8.0.3 |
| API Docs | SpringDoc OpenAPI | 2.4.0 |
| Containerization | Docker + Docker Compose | 3.9 |

---
## Author 

Krishna Singh
[workforkrishnasingh@gmail.com]

