# Clinic CRM — spec, architecture and roadmap

Product: a CRM for a cosmetology clinic (appointments, clients, price list, staff, online booking). The first version is deliberately limited to the platform's *Stage A, lite* (see the platform plan, PLAN.md) and lays the foundations that make the later stages cheap.

## 1. What is built (version 1)

| PLAN block | Status | Notes |
|---|---|---|
| 1. Schedule and appointments | **done** (core) | Day calendar per doctor, statuses, double-booking protection, free-slot search. Waiting list and rooms: later |
| 2. Clients | **done** (core) | Card, tags, source, notes, visit history and stats, search. Balance and Excel import: later |
| 3. Services and prices | **done** (core) | Categories, price, duration, active flag. Excel import: later |
| 4. Staff | **done** (core) | Owner / Admin / Doctor, add/deactivate, password reset. Work schedule per day and custom roles: later |
| 5. Cash and finance | **not yet** (by decision) | Appointment already stores a `price` snapshot, which payments will attach to |
| 9. Online booking | **done** (lite) | Public page `/c/<slug>`: service → doctor → slot → request. No prepayment |
| 6, 7, 8, 10–17 | not started | Warehouse, medical record, messengers, payroll, loyalty, CRM funnels, analytics, integrations, AI, mobile, multi-clinic platform |

## 2. Foundations from PLAN.md ("cheap now, expensive later")

| # | Requirement | How it is done |
|---|---|---|
| 1 | Every record has a clinic | `clinic_id` on every business table; all queries filter by the clinic taken from the token; integration test proves clinic B cannot see or touch clinic A |
| 2 | Branches as an entity | `branches` table; appointments reference a branch; CRUD in settings |
| 3 | Roles/permissions as configuration | **Partial.** Roles are an enum and rules live in two places (`Perm.java` + service checks). Next step: `roles` and `role_permissions` tables, checked through one `can(user, permission)` |
| 4 | Settings per clinic | Timezone, currency, opening hours, slot step, online-booking switch live in `clinics`; message templates will join them |
| 5 | Audit log | `audit_log`, written in the same transaction as the change; owner can browse and filter it |
| 6 | Integration layer | Nothing integrated yet. When WhatsApp/telephony arrive, add a `ports` package (interface per capability) with one adapter per provider |
| 7 | Module flags | **Not yet.** Add a `clinic_modules(clinic_id, module, enabled)` table when the first optional module (cash, warehouse) ships |

## 3. Architecture

```
React (Vite) ──► nginx (static + /api proxy) ──► Spring Boot ──► PostgreSQL 16
 src/api/*  = only code that calls fetch      controller → service → repository → entity
 src/pages  = routes                           Flyway migrations own the schema
 src/components, hooks, auth                   JWT access token + rotating refresh token
```

Backend layers

- `controller` — HTTP only: validation annotations, role annotations (`@PreAuthorize`), status codes. No business logic.
- `service` — business rules and transactions. Every public method receives the `AuthUser` and scopes by `clinicId`.
- `repository` — Spring Data JPA; list filters are `Specification`s so filtering, sorting and paging run in SQL.
- `entity` — JPA entities. Relationships: `Appointment → Client, User(doctor), ClinicService, Branch`; `ClinicService → ServiceCategory`; `Client → tags`.
- `dto` — request/response records. Entities are never serialised directly.
- `exception` — one `ApiExceptionHandler`; errors share one JSON shape and never leak internals.

Frontend rules (from the assignment)

- All HTTP lives in `src/api/*`; components import `clientsApi`, `appointmentsApi`, … and never call `fetch`.
- Filters, search, sort and page are URL query params (`useListParams`), so reload, back button and shared links restore the same view. The guest booking wizard keeps its choices in the URL too.
- Guests see `/`, `/login`, `/signup`, `/c/:slug`. Everything under `/app` needs a session; `/app/staff` needs OWNER/ADMIN; `/app/settings` and `/app/audit` need OWNER.

## 4. Data model

```
clinics 1─* branches
clinics 1─* users (OWNER | ADMIN | DOCTOR) 1─* refresh_tokens
clinics 1─* clients 1─* client_tags
clinics 1─* service_categories 1─* services
appointments *─1 clients, *─1 users(doctor), *─1 services, *─1 branches
clinics 1─* audit_log
```

Notable constraints: unique `lower(email)` for users; unique `(clinic_id, phone)` for clients; `EXCLUDE USING gist (doctor_id WITH =, tstzrange(starts_at, ends_at) WITH &&) WHERE status NOT IN ('CANCELLED','NO_SHOW')` on appointments; `CHECK`s for price, duration and opening hours.

## 5. Security decisions

- Passwords: BCrypt. Login does the same work for unknown emails and wrong passwords (no user enumeration, no timing hint).
- Access JWT 15 min; refresh token is an opaque 256-bit random value stored **hashed**; rotation with reuse detection.
- Role and `active` flag are read from the DB on every request.
- Rate limits on login, signup and public booking.
- No secrets in the repository: `.env` is git-ignored, `.env.example` has placeholders, a missing `JWT_SECRET` produces a random per-process key and a warning. The first account is created through signup; there are no seeded users.
- Known limits of v1: tokens are kept in `localStorage` (XSS would expose them; a strict CSP and httpOnly refresh cookie are the next hardening step); the rate limiter is in-memory (single instance); no email verification or password-reset-by-email yet; doctors can read the whole client list (needed for visits, but should become "clients they have seen" once medical records exist).

## 6. Roadmap (suggested order)

1. **Cash (Stage A finish):** `payments`, `cash_registers`, refunds, daily totals, debts; attach to `appointments`.
2. **Doctor working hours and days off** (slots are currently clinic-wide hours); rooms/equipment as a second resource.
3. **Warehouse** and treatment protocols (consumables written off per service).
4. **Medical record** (Stage B): visit protocol, photos before/after (object storage), consents. Needs the permission model from foundation #3 first.
5. **Reminders and messengers:** provider interface + WhatsApp adapter, scheduled jobs (Redis queue), templates stored per clinic.
6. **Payroll, loyalty, analytics** (Stage C).
7. **Hardening for production:** HTTPS reverse proxy, backups and restore drill, CSP, httpOnly refresh cookie, Redis rate limit, structured logs + metrics, CI pipeline (build, tests, newman).

## 7. Assignment checklist

| Requirement | Where |
|---|---|
| Client frontend, REST API, relational DB | React / Spring Boot / PostgreSQL |
| ≥ 3 models with relationships + ORM | 10 tables, JPA/Hibernate, see §4 |
| ≥ 12 endpoints | 47 (`docs/API.md`) |
| Validation, status codes, error handling | Bean Validation + `ApiExceptionHandler`; 400/401/403/404/409/429 |
| Signup, login, logout, protected routes, permissions | `AuthController`, `RequireAuth`, `@PreAuthorize`, role matrix in `docs/API.md` |
| Guest vs authenticated | Public booking page vs CRM; roles differ again inside the CRM |
| Filter, search, sort, pagination via query params | Clients, services, staff, appointments, audit |
| Frontend CRUD | Clients, services, categories, staff, branches, appointments |
| API services separated from UI | `frontend/src/api/*` |
| Routes and query params survive reload | `useListParams`, nginx SPA fallback |
| API docs + Postman | `docs/API.md`, Swagger UI, `postman/` |
| Docker | `docker-compose.yml`, two Dockerfiles, healthchecks |
| No secrets, no demo credentials | `.env.example` only; first user signs up |
