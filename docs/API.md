# Clinic CRM — API documentation

REST API over JSON. Base URL: `http://localhost:8080/api` (direct) or `http://localhost:3000/api` (through the frontend's nginx).

- **Interactive docs (Swagger UI):** `http://localhost:8080/api/swagger-ui.html`
- **OpenAPI 3 document:** `http://localhost:8080/api/docs`
- **Postman collection:** [`postman/Clinic-CRM.postman_collection.json`](../postman/Clinic-CRM.postman_collection.json) — 117 requests, 160 assertions, runs top to bottom against a clean database.

## Conventions

| Topic | Rule |
|---|---|
| Format | `Content-Type: application/json`, camelCase fields, enums in UPPER_SNAKE |
| Auth | `Authorization: Bearer <accessToken>` on everything except the *Public (guest)* group and `signup / login / refresh / logout` |
| Time | Appointment times are **local to the clinic's timezone**, without offset: `2026-12-17T14:30:00`. Dates are `YYYY-MM-DD`. `createdAt` style fields are UTC instants (`...Z`) |
| Multi-tenancy | Every row belongs to one clinic. The clinic always comes from the token, never from the request, so clinic A cannot read or change clinic B's data (such requests get `404`) |
| IDs | 64-bit integers |

### Pagination, search, filtering, sorting

All list endpoints that return many rows use the same query parameters and the same envelope.

```
GET /api/clients?q=aliya&tag=vip&sort=name,asc&page=2&size=20
```

| Param | Meaning |
|---|---|
| `page` | 1-based page number (default `1`) |
| `size` | Page size, `1..100` (default `20`) |
| `sort` | `field,asc` or `field,desc`. Only whitelisted fields are accepted (listed per endpoint), anything else is `400` |
| other | Endpoint-specific filters, see the tables below |

```json
{ "items": [ ... ], "page": 2, "size": 20, "totalItems": 53, "totalPages": 3 }
```

### Errors

Every error has the same shape and an appropriate status code:

```json
{
  "timestamp": "2026-12-17T10:15:30.123Z",
  "status": 400,
  "error": "Bad Request",
  "message": "email: must be a well-formed email address",
  "fieldErrors": { "email": "must be a well-formed email address" }
}
```

`fieldErrors` is present for validation failures only.

| Status | When |
|---|---|
| `400` | Validation failed, malformed JSON, bad query parameter, unknown sort field |
| `401` | Missing, invalid or expired access token; wrong login; deactivated account |
| `403` | Authenticated, but the role may not do this |
| `404` | Not found — **also** for rows that belong to another clinic |
| `409` | Conflict: duplicate email/phone, doctor already booked, invalid status transition, deleting something still in use |
| `429` | Rate limit exceeded (`Retry-After` header) |
| `500` | Unexpected error. The body never contains stack traces or internals |

## Authentication flow

1. `POST /api/auth/signup` creates a clinic and its **owner** and returns tokens. There are no built-in or demo accounts.
2. `POST /api/auth/login` returns `{ accessToken, refreshToken, expiresIn, user, clinic }`.
3. Send `Authorization: Bearer <accessToken>`. Access tokens are short-lived (15 min).
4. When a request returns `401`, call `POST /api/auth/refresh` with the refresh token. The response contains a **new pair**; the old refresh token is revoked (rotation). Presenting an already-used refresh token is treated as theft: all sessions of that user are revoked.
5. `POST /api/auth/logout` revokes the refresh token. Changing a password or deactivating an employee revokes all their sessions.

Access tokens are stateless JWTs, but the user is re-loaded from the database on every request, so a deactivated account or changed role takes effect immediately.

## Roles and permissions

| Capability | OWNER | ADMIN | DOCTOR | Guest |
|---|:-:|:-:|:-:|:-:|
| Public clinic page, price list, free slots, booking request | ✓ | ✓ | ✓ | ✓ |
| View clients, services, branches, staff list | ✓ | ✓ | ✓ | – |
| Create / edit / delete clients | ✓ | ✓ | – | – |
| Create / edit / delete services and categories | ✓ | ✓ | – | – |
| View appointments | all | all | **own only** | – |
| Create / reschedule / delete appointments | ✓ | ✓ | – | – |
| Change appointment status | all valid transitions | all valid transitions | only `ARRIVED`, `COMPLETED` on own visits | – |
| Manage staff, clinic settings, branches | ✓ | – | – | – |
| Audit log | ✓ | – | – | – |
| Dashboard | clinic-wide | clinic-wide | own numbers | – |

## Appointment lifecycle

| From | May move to |
|---|---|
| `REQUESTED` | `CONFIRMED`, `CANCELLED` |
| `CONFIRMED` | `ARRIVED`, `CANCELLED`, `NO_SHOW` |
| `ARRIVED` | `COMPLETED`, `CANCELLED` |
| `COMPLETED`, `CANCELLED`, `NO_SHOW` | — (final) |

- Created by staff → starts as `CONFIRMED`. Created by a guest on the public page → `REQUESTED` until staff confirm or cancel it.
- Time can only be edited while `REQUESTED` or `CONFIRMED`.
- `COMPLETED`, `CANCELLED`, `NO_SHOW` are final.
- A doctor cannot have two overlapping appointments (`409`). `CANCELLED` and `NO_SHOW` free the slot. Back-to-back is allowed. This is enforced twice: by a check in the service for a friendly message, and by a PostgreSQL exclusion constraint, so even simultaneous requests cannot double-book.

## Endpoints (47)

### Auth

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/auth/change-password` | Change own password (revokes all sessions) |
| `POST` | `/api/auth/login` | Log in with email and password |
| `POST` | `/api/auth/logout` | Log out: revoke the refresh token |
| `GET` | `/api/auth/me` | Current user and clinic |
| `PATCH` | `/api/auth/me` | Update own name and phone |
| `POST` | `/api/auth/refresh` | Exchange a refresh token for a new token pair (the old refresh token is revoked) |
| `POST` | `/api/auth/signup` | Register a clinic and its owner account |

### Clinic settings

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/branches` | List branches |
| `POST` | `/api/branches` | Create a branch (owner) |
| `PUT` | `/api/branches/{id}` | Update or deactivate a branch (owner) |
| `GET` | `/api/clinic` | Clinic settings |
| `PUT` | `/api/clinic` | Update clinic settings (owner) |

### Staff

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/staff` | List staff. Filters: q (name/email/specialty), role, active. Sort: name, role, createdAt |
| `POST` | `/api/staff` | Create an admin or doctor account (owner) |
| `GET` | `/api/staff/{id}` | Get one staff member |
| `PUT` | `/api/staff/{id}` | Update a staff member, optionally resetting the password (owner) |
| `DELETE` | `/api/staff/{id}` | Deactivate a staff member (owner). History is kept. |

### Clients

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/clients` | List clients. Filters: q (name/phone/email), tag, source. Sort: name, createdAt, phone |
| `POST` | `/api/clients` | Create a client (owner, admin) |
| `GET` | `/api/clients/tags` | All tags used in the clinic (for filter dropdowns) |
| `GET` | `/api/clients/{id}` | Client card with visit statistics |
| `PUT` | `/api/clients/{id}` | Update a client (owner, admin) |
| `DELETE` | `/api/clients/{id}` | Delete a client without appointments (owner, admin) |
| `GET` | `/api/clients/{id}/appointments` | Visit history of a client (newest first) |

### Services & prices

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/service-categories` | List service categories |
| `POST` | `/api/service-categories` | Create a category (owner, admin) |
| `PUT` | `/api/service-categories/{id}` | Rename or reorder a category (owner, admin) |
| `DELETE` | `/api/service-categories/{id}` | Delete an empty category (owner, admin) |
| `GET` | `/api/services` | List services. Filters: q, categoryId, active, minPrice, maxPrice. Sort: name, price, duration, createdAt |
| `POST` | `/api/services` | Create a service (owner, admin) |
| `GET` | `/api/services/{id}` | Get one service |
| `PUT` | `/api/services/{id}` | Update a service (owner, admin) |
| `DELETE` | `/api/services/{id}` | Delete a service that was never booked (owner, admin) |

### Appointments

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/appointments` | List appointments. Filters: from/to (dates, inclusive), doctorId, clientId, serviceId, branchId, status (repeatable or comma-separated), source, q (client name/phone). Sort: startsAt, createdAt, status. Doctors only see their own appointments. |
| `POST` | `/api/appointments` | Book an appointment (owner, admin). 409 if the doctor is busy. |
| `GET` | `/api/appointments/availability` | Free start times of a doctor for a service on a date (owner, admin) |
| `GET` | `/api/appointments/{id}` | Get one appointment |
| `PUT` | `/api/appointments/{id}` | Reschedule or change an appointment while it is requested/confirmed (owner, admin) |
| `DELETE` | `/api/appointments/{id}` | Delete an appointment (owner, admin). Prefer CANCELLED to keep history. |
| `PATCH` | `/api/appointments/{id}/status` | Move an appointment through its lifecycle. Doctors may only set ARRIVED/COMPLETED on their own visits. |

### Public (guest)

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/public/clinics/{slug}` | Clinic card: name, hours, branches |
| `POST` | `/api/public/clinics/{slug}/booking-requests` | Request an appointment. It is created as REQUESTED until staff confirm it. Rate limited per IP. |
| `GET` | `/api/public/clinics/{slug}/doctors` | Doctors who accept online bookings |
| `GET` | `/api/public/clinics/{slug}/services` | Active services (price list) |
| `GET` | `/api/public/clinics/{slug}/slots` | Free slots of a doctor for a service on a date |

### Dashboard & audit

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/audit` | Audit journal (owner). Filters: entityType, action, userId, from, to. Sort: createdAt |
| `GET` | `/api/dashboard` | Today at a glance (doctors see only their own numbers) |

## Filters and sort fields per list endpoint

| Endpoint | Filters | `sort` fields (default) |
|---|---|---|
| `GET /api/clients` | `q` (name, phone digits, email), `tag`, `source` | `name`, `createdAt`, `phone` (`name,asc`) |
| `GET /api/services` | `q`, `categoryId`, `active`, `minPrice`, `maxPrice` | `name`, `price`, `duration`, `createdAt` (`name,asc`) |
| `GET /api/staff` | `q`, `role`, `active` | `name`, `role`, `createdAt` (`name,asc`) |
| `GET /api/appointments` | `from`, `to` (dates, inclusive), `doctorId`, `clientId`, `serviceId`, `branchId`, `status` (repeat or comma-separate), `source` (`STAFF`/`ONLINE`), `q` (client name/phone) | `startsAt`, `createdAt`, `status` (`startsAt,asc`) |
| `GET /api/clients/{id}/appointments` | – | newest first |
| `GET /api/audit` | `entityType`, `action`, `userId`, `from`, `to` | `createdAt` (`createdAt,desc`) |

## Examples

**Sign up a clinic**

```http
POST /api/auth/signup
{ "clinicName": "Estel Cosmetology", "fullName": "Aigerim Owner",
  "email": "owner@example.com", "password": "Passw0rd!", "phone": "+7 701 000 11 22" }
```
→ `201` `{ "accessToken": "...", "refreshToken": "...", "expiresIn": 900, "tokenType": "Bearer", "user": {...}, "clinic": { "slug": "estel-cosmetology", ... } }`

**Book an appointment (staff)**

```http
POST /api/appointments
Authorization: Bearer <token>
{ "clientId": 1, "doctorId": 2, "serviceId": 1, "startsAt": "2026-12-20T10:00:00", "comment": "First visit" }
```
→ `201` with the appointment, `endsAt` computed from the service duration and `price` copied from the service at booking time.
→ `409` `{ "message": "The doctor is already booked for this time", ... }` when the doctor is busy.

**Guest requests a visit (no token)**

```http
GET  /api/public/clinics/estel-cosmetology/slots?doctorId=2&serviceId=1&date=2026-12-20
POST /api/public/clinics/estel-cosmetology/booking-requests
{ "fullName": "Online Guest", "phone": "+7 707 111 22 33", "serviceId": 1, "doctorId": 2, "startsAt": "2026-12-20T12:00:00" }
```
→ `201` `{ "reference": 7, "status": "REQUESTED", ... }`. The client record is created (or matched by phone), and staff see the request in *Appointments → Заявка*.

## Validation notes

- Phones are normalised to `+<digits>` (`8 (701) 123-45-67` → `+77011234567`) and must be unique per clinic.
- Passwords: 8–64 characters with at least one letter and one digit.
- Tags are lower-cased and de-duplicated.
- A client with appointments, a service used by appointments, or a category with services cannot be deleted (`409`); deactivate the service instead. Staff are never hard-deleted: `DELETE /api/staff/{id}` deactivates.
- Public booking: slots only for today … +90 days, only on free slot boundaries; at most 3 pending requests per phone; rate limited per IP (default 30/hour).

## Rate limits (per client IP)

| Endpoint | Default | Env var |
|---|---|---|
| `POST /api/auth/login` | 20 / minute | `RATE_LIMIT_LOGIN_MAX` |
| `POST /api/auth/signup` | 15 / hour | `RATE_LIMIT_SIGNUP_MAX` |
| `POST /api/public/clinics/*/booking-requests` | 30 / hour | `RATE_LIMIT_BOOKING_MAX` |
