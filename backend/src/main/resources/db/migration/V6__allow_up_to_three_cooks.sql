ALTER TABLE cooking_assignment_members
    DROP CONSTRAINT IF EXISTS cooking_assignment_members_slot_order_check;

ALTER TABLE cooking_assignment_members
    ADD CONSTRAINT cooking_assignment_members_slot_order_check
    CHECK (slot_order BETWEEN 1 AND 3);
