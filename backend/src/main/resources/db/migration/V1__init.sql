-- Clinic CRM: initial schema.
-- Multi-tenancy: every business table carries clinic_id. Today one clinic = one tenant,
-- but nothing in the schema has to change when a second clinic signs up.

CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE clinics (
    id                     BIGSERIAL PRIMARY KEY,
    name                   VARCHAR(150) NOT NULL,
    slug                   VARCHAR(80)  NOT NULL UNIQUE,
    timezone               VARCHAR(60)  NOT NULL DEFAULT 'Asia/Almaty',
    currency               VARCHAR(3)   NOT NULL DEFAULT 'KZT',
    open_time              TIME         NOT NULL DEFAULT '09:00',
    close_time             TIME         NOT NULL DEFAULT '20:00',
    slot_minutes           INT          NOT NULL DEFAULT 30,
    online_booking_enabled BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT clinics_hours_chk CHECK (close_time > open_time),
    CONSTRAINT clinics_slot_chk CHECK (slot_minutes BETWEEN 5 AND 240)
);

CREATE TABLE branches (
    id         BIGSERIAL PRIMARY KEY,
    clinic_id  BIGINT       NOT NULL REFERENCES clinics (id),
    name       VARCHAR(120) NOT NULL,
    address    VARCHAR(255),
    phone      VARCHAR(30),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_branches_clinic ON branches (clinic_id);

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    clinic_id     BIGINT       NOT NULL REFERENCES clinics (id),
    email         VARCHAR(190) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    phone         VARCHAR(30),
    role          VARCHAR(20)  NOT NULL,
    specialty     VARCHAR(120),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT users_role_chk CHECK (role IN ('OWNER', 'ADMIN', 'DOCTOR'))
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));
CREATE INDEX idx_users_clinic ON users (clinic_id);

-- Opaque refresh tokens: only the SHA-256 hash is stored, so a DB leak does not leak sessions.
CREATE TABLE refresh_tokens (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked    BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_refresh_user ON refresh_tokens (user_id);

CREATE TABLE clients (
    id         BIGSERIAL PRIMARY KEY,
    clinic_id  BIGINT       NOT NULL REFERENCES clinics (id),
    full_name  VARCHAR(150) NOT NULL,
    phone      VARCHAR(20)  NOT NULL,
    email      VARCHAR(190),
    birth_date DATE,
    source     VARCHAR(50),
    notes      TEXT,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_clients_phone UNIQUE (clinic_id, phone)
);
CREATE INDEX idx_clients_name ON clients (clinic_id, lower(full_name));

CREATE TABLE client_tags (
    client_id BIGINT      NOT NULL REFERENCES clients (id) ON DELETE CASCADE,
    tag       VARCHAR(40) NOT NULL,
    PRIMARY KEY (client_id, tag)
);

CREATE TABLE service_categories (
    id         BIGSERIAL PRIMARY KEY,
    clinic_id  BIGINT       NOT NULL REFERENCES clinics (id),
    name       VARCHAR(120) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    CONSTRAINT uq_category_name UNIQUE (clinic_id, name)
);

CREATE TABLE services (
    id               BIGSERIAL PRIMARY KEY,
    clinic_id        BIGINT         NOT NULL REFERENCES clinics (id),
    category_id      BIGINT REFERENCES service_categories (id),
    name             VARCHAR(150)   NOT NULL,
    description      TEXT,
    price            NUMERIC(12, 2) NOT NULL,
    duration_minutes INT            NOT NULL,
    active           BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT services_price_chk CHECK (price >= 0),
    CONSTRAINT services_duration_chk CHECK (duration_minutes BETWEEN 5 AND 600)
);
CREATE INDEX idx_services_clinic ON services (clinic_id, active);

CREATE TABLE appointments (
    id         BIGSERIAL PRIMARY KEY,
    clinic_id  BIGINT         NOT NULL REFERENCES clinics (id),
    branch_id  BIGINT         NOT NULL REFERENCES branches (id),
    client_id  BIGINT         NOT NULL REFERENCES clients (id),
    doctor_id  BIGINT         NOT NULL REFERENCES users (id),
    service_id BIGINT         NOT NULL REFERENCES services (id),
    starts_at  TIMESTAMPTZ    NOT NULL,
    ends_at    TIMESTAMPTZ    NOT NULL,
    status     VARCHAR(20)    NOT NULL,
    source     VARCHAR(20)    NOT NULL,
    comment    TEXT,
    price      NUMERIC(12, 2) NOT NULL,
    created_by BIGINT REFERENCES users (id),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT appointments_time_chk CHECK (ends_at > starts_at),
    CONSTRAINT appointments_status_chk CHECK (status IN
        ('REQUESTED', 'CONFIRMED', 'ARRIVED', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    CONSTRAINT appointments_source_chk CHECK (source IN ('STAFF', 'ONLINE')),
    -- Safety net against double booking, also under concurrent requests.
    CONSTRAINT appointments_no_doctor_overlap EXCLUDE USING gist (
        doctor_id WITH =,
        tstzrange(starts_at, ends_at) WITH &&
    ) WHERE (status NOT IN ('CANCELLED', 'NO_SHOW'))
);
CREATE INDEX idx_appt_clinic_time ON appointments (clinic_id, starts_at);
CREATE INDEX idx_appt_doctor_time ON appointments (doctor_id, starts_at);
CREATE INDEX idx_appt_client ON appointments (client_id);

CREATE TABLE audit_log (
    id          BIGSERIAL PRIMARY KEY,
    clinic_id   BIGINT       NOT NULL REFERENCES clinics (id),
    user_id     BIGINT,
    actor       VARCHAR(190) NOT NULL,
    action      VARCHAR(40)  NOT NULL,
    entity_type VARCHAR(40)  NOT NULL,
    entity_id   BIGINT,
    details     TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_clinic_time ON audit_log (clinic_id, created_at DESC);
