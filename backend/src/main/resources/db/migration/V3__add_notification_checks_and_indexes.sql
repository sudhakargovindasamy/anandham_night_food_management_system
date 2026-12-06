ALTER TABLE notifications
    ADD CONSTRAINT chk_notifications_type
        CHECK (type IN ('COOKING_ASSIGNED', 'CLEANING_ASSIGNED', 'UPCOMING_REMINDER', 'ASSIGNMENT_CHANGED')),
    ADD CONSTRAINT chk_notifications_channel
        CHECK (channel IN ('IN_APP', 'SMS')),
    ADD CONSTRAINT chk_notifications_delivery_status
        CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'PROVIDER_NOT_CONFIGURED'));

CREATE INDEX idx_food_items_record
    ON food_items (food_record_id);

CREATE INDEX idx_notifications_channel_status_created
    ON notifications (channel, delivery_status, created_at DESC);

CREATE INDEX idx_notifications_reminder_lookup
    ON notifications (recipient_member_id, type, reference_date, channel);
