-- V2: integrity rules in the database (UNIQUE, CHECK, FK indexes), new columns and the metric catalog.
--
-- Existing data policy: duplicates are NOT auto-deduplicated. If a dev database already contains rows that
-- violate a new UNIQUE or CHECK rule, this migration fails on purpose: failing is safer than silently
-- deleting or rewriting rows. Fix the data by hand and re-run.

-- ------------------------------------------------------------------ app_user
-- Case-insensitive email uniqueness replaces the case-sensitive V1 constraint.
ALTER TABLE app_user DROP CONSTRAINT uk_app_user_email;
CREATE UNIQUE INDEX uq_app_user_email ON app_user (lower(email));
ALTER TABLE app_user ADD CONSTRAINT ck_app_user_role
    CHECK (role IN ('ADMIN', 'TEACHER', 'TECHNICIAN', 'STUDENT'));
ALTER TABLE app_user ADD COLUMN active     BOOLEAN     NOT NULL DEFAULT true;
ALTER TABLE app_user ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- ------------------------------------------------------------------ building
ALTER TABLE building ADD CONSTRAINT uq_building_name UNIQUE (name);
ALTER TABLE building ADD COLUMN created_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- ----------------------------------------------------------------- classroom
ALTER TABLE classroom ADD CONSTRAINT uq_classroom_building_code UNIQUE (building_id, code);
ALTER TABLE classroom ADD CONSTRAINT ck_classroom_floor CHECK (floor >= 0);
ALTER TABLE classroom ADD CONSTRAINT ck_classroom_capacity CHECK (capacity > 0);
ALTER TABLE classroom ADD COLUMN active BOOLEAN NOT NULL DEFAULT true;
CREATE INDEX idx_classroom_building ON classroom (building_id);

-- -------------------------------------------------------------------- device
ALTER TABLE device ADD CONSTRAINT uq_device_mqtt_topic UNIQUE (mqtt_topic);
ALTER TABLE device ADD CONSTRAINT uq_device_classroom_name UNIQUE (classroom_id, name);
ALTER TABLE device ADD CONSTRAINT ck_device_type
    CHECK (type IN ('TEMPERATURE', 'HUMIDITY', 'OCCUPANCY', 'LIGHT', 'ACTUATOR', 'CAMERA'));
ALTER TABLE device ADD CONSTRAINT ck_device_status
    CHECK (status IN ('ONLINE', 'OFFLINE', 'MAINTENANCE', 'RETIRED'));
ALTER TABLE device ADD COLUMN last_seen_at TIMESTAMPTZ;
ALTER TABLE device ADD COLUMN created_at   TIMESTAMPTZ NOT NULL DEFAULT now();
CREATE INDEX idx_device_classroom ON device (classroom_id);

-- --------------------------------------------------------------- metric_type
CREATE TABLE metric_type (
    code         VARCHAR(50)      PRIMARY KEY,
    display_name VARCHAR(100)     NOT NULL,
    unit         VARCHAR(20),
    min_valid    DOUBLE PRECISION,
    max_valid    DOUBLE PRECISION,
    CONSTRAINT ck_metric_type_range CHECK (min_valid IS NULL OR max_valid IS NULL OR min_valid < max_valid)
);

INSERT INTO metric_type (code, display_name, unit, min_valid, max_valid) VALUES
    ('temperature', 'Temperatura',       'C',        -10,  60),
    ('humidity',    'Humedad',           '%',          0, 100),
    ('occupancy',   'Ocupacion',         'personas',   0, 500),
    ('light',       'Iluminancia',       'lux',        0, 100000),
    ('power_state', 'Estado de energia', NULL,         0, 1);

-- Migration safety for existing readings: the FK below must never fail on legacy rows. Decision:
--   1. normalize existing codes (trim + lowercase) so e.g. ' Temperature ' maps to the seeded 'temperature';
--   2. register every remaining distinct unknown code in the catalog (display_name = code, no limits),
--      so no reading is deleted or rewritten beyond normalization. Curate these rows later if needed.
UPDATE reading SET metric = lower(btrim(metric)) WHERE metric <> lower(btrim(metric));

INSERT INTO metric_type (code, display_name)
SELECT DISTINCT r.metric, r.metric
FROM reading r
WHERE NOT EXISTS (SELECT 1 FROM metric_type m WHERE m.code = r.metric);

ALTER TABLE reading ADD CONSTRAINT fk_reading_metric_type FOREIGN KEY (metric) REFERENCES metric_type (code);
-- idx_reading_device_recorded_at (V1) stays as is until the V3 partitioning.
