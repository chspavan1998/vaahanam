-- Vaahanam initial schema (§10 data model + PostGIS)

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    phone           VARCHAR(20) NOT NULL UNIQUE,
    email           VARCHAR(255),
    display_name    VARCHAR(120) NOT NULL,
    password_hash   VARCHAR(255) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE refresh_tokens (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(255) NOT NULL UNIQUE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);

CREATE TABLE saved_place (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    label           VARCHAR(80) NOT NULL,
    lat             DOUBLE PRECISION NOT NULL,
    lng             DOUBLE PRECISION NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_saved_place_user ON saved_place(user_id);

CREATE TABLE journey (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    origin          geometry(Point, 4326) NOT NULL,
    destination     geometry(Point, 4326) NOT NULL,
    state           VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    total_fare      NUMERIC(10, 2),
    total_minutes   INTEGER,
    started_at      TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_journey_user ON journey(user_id);
CREATE INDEX idx_journey_origin ON journey USING GIST(origin);
CREATE INDEX idx_journey_destination ON journey USING GIST(destination);

CREATE TABLE journey_leg (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journey_id      UUID NOT NULL REFERENCES journey(id) ON DELETE CASCADE,
    seq             INTEGER NOT NULL,
    mode            VARCHAR(20) NOT NULL,
    provider_code   VARCHAR(40),
    from_point      geometry(Point, 4326) NOT NULL,
    to_point        geometry(Point, 4326) NOT NULL,
    fare            NUMERIC(10, 2),
    eta_minutes     INTEGER,
    leg_state       VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    external_ref    VARCHAR(255),
    handoff_url     TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (journey_id, seq)
);

CREATE INDEX idx_journey_leg_journey ON journey_leg(journey_id);

CREATE TABLE provider_token (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider_code   VARCHAR(40) NOT NULL,
    access_token_enc TEXT NOT NULL,
    refresh_token_enc TEXT,
    expires_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, provider_code)
);

CREATE TABLE carpool_ride (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    host_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    origin          geometry(Point, 4326) NOT NULL,
    destination     geometry(Point, 4326) NOT NULL,
    route_line      geometry(LineString, 4326) NOT NULL,
    depart_time     TIME NOT NULL,
    depart_window_minutes INTEGER NOT NULL DEFAULT 15,
    recurring_days  VARCHAR(20),
    seats_total     INTEGER NOT NULL,
    seats_available INTEGER NOT NULL,
    price_per_seat  NUMERIC(10, 2) NOT NULL DEFAULT 0,
    vehicle_type    VARCHAR(20) NOT NULL DEFAULT 'CAR',
    notes           TEXT,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_carpool_ride_host ON carpool_ride(host_id);
CREATE INDEX idx_carpool_ride_route ON carpool_ride USING GIST(route_line);
CREATE INDEX idx_carpool_ride_origin ON carpool_ride USING GIST(origin);
CREATE INDEX idx_carpool_ride_destination ON carpool_ride USING GIST(destination);

CREATE TABLE carpool_booking (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ride_id         UUID NOT NULL REFERENCES carpool_ride(id) ON DELETE CASCADE,
    rider_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    seats           INTEGER NOT NULL DEFAULT 1,
    status          VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_carpool_booking_ride ON carpool_booking(ride_id);
CREATE INDEX idx_carpool_booking_rider ON carpool_booking(rider_id);

CREATE TABLE payment (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id      UUID REFERENCES carpool_booking(id) ON DELETE SET NULL,
    amount          NUMERIC(10, 2) NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    gateway_ref     VARCHAR(255),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE rating (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rater_id        UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    ride_id         UUID NOT NULL REFERENCES carpool_ride(id) ON DELETE CASCADE,
    stars           INTEGER NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (rater_id, ride_id)
);

CREATE INDEX idx_rating_ride ON rating(ride_id);
