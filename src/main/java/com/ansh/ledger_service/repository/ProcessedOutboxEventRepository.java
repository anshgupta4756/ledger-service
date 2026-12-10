package com.ansh.ledger_service.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProcessedOutboxEventRepository {

	private final JdbcTemplate jdbcTemplate;

	public ProcessedOutboxEventRepository(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public boolean markProcessed(long eventId) {
		return jdbcTemplate.update("""
				INSERT INTO processed_outbox_events (event_id)
				VALUES (?)
				ON CONFLICT (event_id) DO NOTHING
				""", eventId) == 1;
	}
}
