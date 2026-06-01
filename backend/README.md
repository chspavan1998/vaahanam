# Vaahanam Backend

Spring Boot modular-monolith for door-to-door journey orchestration (ride → metro → ride), multi-provider price compare, and carpool marketplace.

## Prerequisites

- Java 21+ (Java 25 works)
- Docker Desktop (Postgres + PostGIS + Redis)

## Quick start

```bash
# 1. Start databases
cd backend
docker compose up -d

# 2. Run the API (first run downloads Maven deps)
./mvnw spring-boot:run          # Linux/macOS
.\mvnw.cmd spring-boot:run      # Windows

# 3. Open Swagger UI
# http://localhost:8080/swagger-ui.html
```

The `local` profile seeds demo users on first boot:

| Phone           | Password     | Role        |
|-----------------|--------------|-------------|
| +919876543210   | password123  | Carpool host |
| +919876543211   | password123  | Rider        |

## API overview

| Area | Endpoints |
|------|-----------|
| Auth | `POST /api/v1/auth/register`, `/login`, `/refresh` |
| Pricing | `POST /api/v1/pricing/compare` |
| Journey | `POST /api/v1/journeys/suggest`, `/plan`, `/journeys`, state machine |
| **Session booking** | `POST /api/v1/journeys/session/start`, `GET .../{id}/automation`, leg quote/handoff/complete |
| Rapido link (legacy) | `GET /link/rapido` — server token replay does not work for live fares |

### Ride + metro + ride (recommended)

Vaahanam plans the route; **live Rapido fares and booking stay in the user's Rapido session** (WebView or browser tab). We do not store Rapido tokens on the server.

1. `POST /api/v1/journeys/session/start` with origin/destination → returns `journeyId` and `sessionUrl`
2. Open `sessionUrl?token=<jwt>` (or `/ride/session?journeyId=...&token=...`)
3. Install `tools/rapido-capture-extension` (desktop) or inject `static/link/rapido/capture.inject.js` in a mobile WebView on `m.rapido.bike`
4. Log into Rapido once; complete leg 1 manually; leg 3 can auto-fetch fare in the same session

| Leg booking | `POST /api/v1/legs/{id}/book` |
| Metro | `POST /api/v1/metro/prepare` |
| Carpool | `POST /api/v1/carpool/rides`, `GET .../search`, `POST .../{id}/book`, `POST .../{id}/rate` |

See [`requests.http`](requests.http) for copy-paste examples.

## Package layout

```
com.vaahanam
├── identity        # JWT auth
├── journey         # Orchestration engine
├── pricing         # Multi-provider compare
├── providers       # ONDC / DeepLink / Metro adapters
├── carpool         # Host/join marketplace
├── location        # (V1 stub) WebSocket tracking
├── notifications   # (V1 stub) FCM
├── safety          # (V1 stub) SOS / trip-share
└── platform        # Security, config, geo utils
```

## Configuration

| Variable | Default | Notes |
|----------|---------|-------|
| `JWT_SECRET` | dev placeholder | Use a 256-bit+ secret in production |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/vaahanam` | Neon in prod |

## Health check

```bash
curl http://localhost:8080/actuator/health
```
