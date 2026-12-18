# Clinic CRM

A CRM for a cosmetology clinic: schedule per doctor without double bookings, client cards with visit history, price list, staff with roles, an audit log, and a public online-booking page for patients.

Built as the foundation of a larger platform (cash desk, warehouse, medical records, messengers, many clinics) — see [`docs/SPEC.md`](docs/SPEC.md) for what exists, what was prepared for later, and the roadmap.

| Layer | Stack |
|---|---|
| Frontend | React 18, React Router 6, Vite, plain CSS (Russian UI) — served by nginx |
| Backend | Java 21, Spring Boot 3.5 (Web, Security, Data JPA, Validation), JWT, springdoc OpenAPI |
| Database | PostgreSQL 16, schema managed by Flyway |
| Packaging | Docker Compose (db + backend + frontend), healthchecks on all three |

## Run it

Requires only Docker.

```bash
cp .env.example .env          # then edit .env: set DB_PASSWORD (and JWT_SECRET, see below)
docker compose up --build
```

| What | URL |
|---|---|
| Application | http://localhost:3000 |
| API (via nginx) | http://localhost:3000/api |
| API (direct, for Postman) | http://localhost:8080/api |
| Swagger UI | http://localhost:8080/api/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/api/docs |

**There are no demo accounts.** Open http://localhost:3000, press *Зарегистрировать клинику*, and you become the owner of a new clinic. Add an administrator and a doctor under *Сотрудники*, add services under *Услуги и цены*, and the clinic's public booking page appears at `http://localhost:3000/c/<clinic-slug>` (the link is in the sidebar and in *Настройки*).

Stop with `docker compose down`; add `-v` to also wipe the database.

### Configuration (`.env`)

| Variable | Meaning |
|---|---|
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | PostgreSQL credentials (used by both the database and the backend). `DB_USER` and `DB_PASSWORD` are required |
| `JWT_SECRET` | Signing key, ≥ 32 chars: `openssl rand -base64 48`. If empty, a random key is generated at start and everyone is logged out after a restart |
| `JWT_ACCESS_TTL_MINUTES`, `JWT_REFRESH_TTL_DAYS` | Token lifetimes (15 min / 7 days) |
| `RATE_LIMIT_LOGIN_MAX`, `RATE_LIMIT_SIGNUP_MAX`, `RATE_LIMIT_BOOKING_MAX` | Per-IP limits (20/min, 15/h, 30/h) |
| `CORS_ALLOWED_ORIGINS` | Only needed when the frontend runs on another origin than the API |

`.env` is git-ignored. Never commit it.

## Test it

**API contract — Postman / newman.** Import [`postman/Clinic-CRM.postman_collection.json`](postman/Clinic-CRM.postman_collection.json) and run the whole collection (Collection Runner), or from the command line:

```bash
docker run --rm -v "$PWD/postman":/etc/newman postman/newman run Clinic-CRM.postman_collection.json \
  --env-var "baseUrl=http://host.docker.internal:8080/api"
```

117 requests / 160 assertions: signup, token refresh and reuse detection, every CRUD, validation errors, role permissions (admin / doctor), double-booking, status machine, guest booking, tenant isolation, logout. Each run signs up a fresh clinic, so it can be repeated on the same database. Variables (`baseUrl`, tokens, ids) are collection variables; there are no secrets inside.

**Backend unit + integration tests** (the integration tests start a real PostgreSQL via Testcontainers, so Docker must be running):

```bash
cd backend && mvn verify
```

Without a local Maven/JDK:

```bash
docker run --rm -v "$PWD/backend":/app -v clinic-m2:/root/.m2 -v /var/run/docker.sock:/var/run/docker.sock \
  -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal -w /app maven:3.9-eclipse-temurin-21 mvn verify
```

## Develop

```bash
docker compose up db -d                 # database only (publish the port yourself if you run the backend on the host)
cd backend && mvn spring-boot:run       # needs JDK 21, Maven, and DB_* env vars
cd frontend && npm install && npm run dev   # http://localhost:5173, /api is proxied to :8080
```

## Project layout

```
backend/    Spring Boot app (controller → service → repository → entity), Flyway migrations, tests
frontend/   React app: src/api (HTTP only), src/pages, src/components, src/hooks, src/auth
postman/    Postman collection
docs/       API.md (reference), SPEC.md (architecture, decisions, roadmap)
```

## Roles at a glance

| | Owner | Administrator | Doctor | Guest |
|---|:-:|:-:|:-:|:-:|
| Online booking page | ✓ | ✓ | ✓ | ✓ |
| Schedule, clients, services | edit | edit | read, own visits only | – |
| Confirm online requests, book, reschedule | ✓ | ✓ | – | – |
| Mark visit arrived / completed | ✓ | ✓ | own | – |
| Staff, settings, branches, audit log | ✓ | – | – | – |

Full matrix and every endpoint: [`docs/API.md`](docs/API.md).

## Production notes

- Remove the `8080:8080` port mapping of the backend in `docker-compose.yml`; the browser should only reach nginx.
- Put HTTPS in front (the compose file serves plain HTTP) and set a fixed `JWT_SECRET`.
- Back up the `pgdata` volume (`pg_dump`) and rehearse a restore.
- Patient data is sensitive: choose hosting and retention according to the law that applies to your clinic before storing real records.
