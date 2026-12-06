ALTER TABLE cleaning_assignments
    ADD COLUMN IF NOT EXISTS rotation_cycle BIGINT NULL,
    ADD COLUMN IF NOT EXISTS removed_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS removed_by_user_id BIGINT NULL REFERENCES users(id),
    ADD COLUMN IF NOT EXISTS removal_reason VARCHAR(500) NULL;

ALTER TABLE cleaning_assignments DROP CONSTRAINT IF EXISTS cleaning_assignments_status_check;
ALTER TABLE cleaning_assignments
    ADD CONSTRAINT cleaning_assignments_status_check
    CHECK (status IN ('PENDING', 'COMPLETED', 'REMOVED'));

ALTER TABLE cleaning_assignments DROP CONSTRAINT IF EXISTS cleaning_assignments_assignment_date_key;
DROP INDEX IF EXISTS cleaning_assignments_assignment_date_key;
CREATE UNIQUE INDEX IF NOT EXISTS uq_cleaning_active_assignment_date
    ON cleaning_assignments (assignment_date)
    WHERE status <> 'REMOVED';

CREATE INDEX IF NOT EXISTS idx_cleaning_cycle_member
    ON cleaning_assignments (rotation_cycle, member_id);
