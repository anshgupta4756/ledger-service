CREATE TABLE processed_outbox_events (
    event_id BIGINT PRIMARY KEY REFERENCES outbox_events (id),
    processed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
