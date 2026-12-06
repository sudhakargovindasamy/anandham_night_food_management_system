CREATE TABLE roles (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(20) NOT NULL UNIQUE
);

CREATE TABLE members (
    id BIGSERIAL PRIMARY KEY,
    member_code VARCHAR(30) NOT NULL UNIQUE,
    full_name VARCHAR(120) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    registration_date DATE NOT NULL DEFAULT CURRENT_DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'INACTIVE')),
    deactivated_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_members_active_phone
    ON members (phone_number)
    WHERE status = 'ACTIVE';

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(60) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role_id BIGINT NOT NULL REFERENCES roles(id),
    member_id BIGINT NULL UNIQUE REFERENCES members(id) ON DELETE RESTRICT,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE cooking_assignments (
    id BIGSERIAL PRIMARY KEY,
    assignment_date DATE NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'COMPLETED')),
    completed_at TIMESTAMPTZ NULL,
    notes TEXT NULL,
    created_by_user_id BIGINT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE cooking_assignment_members (
    id BIGSERIAL PRIMARY KEY,
    cooking_assignment_id BIGINT NOT NULL REFERENCES cooking_assignments(id) ON DELETE CASCADE,
    member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    slot_order SMALLINT NOT NULL CHECK (slot_order IN (1, 2)),
    CONSTRAINT uq_cooking_assignment_member UNIQUE (cooking_assignment_id, member_id),
    CONSTRAINT uq_cooking_assignment_slot UNIQUE (cooking_assignment_id, slot_order)
);

CREATE INDEX idx_cooking_members_member ON cooking_assignment_members (member_id);

CREATE TABLE cleaning_assignments (
    id BIGSERIAL PRIMARY KEY,
    assignment_date DATE NOT NULL UNIQUE,
    member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'COMPLETED')),
    completed_at TIMESTAMPTZ NULL,
    completed_by_user_id BIGINT NULL REFERENCES users(id),
    notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_cleaning_member_date ON cleaning_assignments (member_id, assignment_date);

CREATE TABLE food_records (
    id BIGSERIAL PRIMARY KEY,
    assignment_date DATE NOT NULL UNIQUE,
    cooking_assignment_id BIGINT NULL REFERENCES cooking_assignments(id) ON DELETE SET NULL,
    meal_info VARCHAR(255) NULL,
    notes TEXT NULL,
    last_updated_by_member_id BIGINT NULL REFERENCES members(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE food_items (
    id BIGSERIAL PRIMARY KEY,
    food_record_id BIGINT NOT NULL REFERENCES food_records(id) ON DELETE CASCADE,
    item_name VARCHAR(120) NOT NULL,
    quantity_or_portion VARCHAR(80) NULL,
    notes VARCHAR(255) NULL,
    added_by_member_id BIGINT NULL REFERENCES members(id) ON DELETE RESTRICT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    recipient_member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    recipient_phone VARCHAR(20) NOT NULL,
    type VARCHAR(40) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    title VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    reference_date DATE NULL,
    delivery_status VARCHAR(35) NOT NULL,
    provider_name VARCHAR(50) NULL,
    provider_message_id VARCHAR(120) NULL,
    error_message TEXT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    sent_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notifications_recipient ON notifications (recipient_member_id, created_at DESC);

CREATE TABLE assignment_history (
    id BIGSERIAL PRIMARY KEY,
    assignment_type VARCHAR(20) NOT NULL CHECK (assignment_type IN ('COOKING', 'CLEANING')),
    assignment_date DATE NOT NULL,
    member_id BIGINT NOT NULL REFERENCES members(id) ON DELETE RESTRICT,
    action VARCHAR(30) NOT NULL,
    performed_by_user_id BIGINT NULL REFERENCES users(id),
    details TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_history_date_type ON assignment_history (assignment_date, assignment_type);
CREATE INDEX idx_history_member_date ON assignment_history (member_id, assignment_date);
