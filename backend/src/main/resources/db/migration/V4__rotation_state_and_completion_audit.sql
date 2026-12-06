ALTER TABLE cooking_assignments
    ADD COLUMN completed_by_user_id BIGINT NULL REFERENCES users(id);

CREATE TABLE rotation_state (
    assignment_type VARCHAR(20) PRIMARY KEY CHECK (assignment_type IN ('COOKING', 'CLEANING')),
    current_cycle BIGINT NOT NULL DEFAULT 1 CHECK (current_cycle >= 1),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO rotation_state (assignment_type, current_cycle)
VALUES ('COOKING', 1), ('CLEANING', 1);

CREATE TABLE rotation_cycle_progress (
    id BIGSERIAL PRIMARY KEY,
    assignment_type VARCHAR(20) NOT NULL CHECK (assignment_type IN ('COOKING', 'CLEANING')),
    cycle_number BIGINT NOT NULL CHECK (cycle_number >= 1),
    member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_rotation_cycle_member UNIQUE (assignment_type, cycle_number, member_id)
);

CREATE INDEX idx_rotation_progress_type_cycle
    ON rotation_cycle_progress (assignment_type, cycle_number);
