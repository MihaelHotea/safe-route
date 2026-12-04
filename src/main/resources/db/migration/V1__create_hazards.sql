CREATE EXTENSION IF NOT EXISTS postgis;
CREATE TABLE hazards
(
    id          BIGSERIAL PRIMARY KEY,
    type        TEXT        NOT NULL CHECK ( type IN ('pothole', 'blocked_lane', 'construction',
                                                      'dangerous_crossing', 'broken_glass', 'other')),
    description TEXT,
    location    GEOMETRY(Point,4326) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL Default now(),
    expires_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX hazards_location_idx ON hazards USING GIST(location);
CREATE INDEX hazards_expires_at_idx ON hazards (expires_at);
