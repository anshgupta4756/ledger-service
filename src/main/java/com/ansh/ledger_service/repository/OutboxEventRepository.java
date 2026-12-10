package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.api.dto.TransactionResponse;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class OutboxEventRepository {

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;

	public OutboxEventRepository(JdbcTemplate jdbcTemplate, JsonMapper jsonMapper) {
		this.jdbcTemplate = jdbcTemplate;
		this.jsonMapper = jsonMapper;
	}

	public void insert(String eventType, long aggregateId, TransactionResponse response) {
		try {
			String payload = jsonMapper.writeValueAsString(response);
			jdbcTemplate.update("""
					INSERT INTO outbox_events (event_type, aggregate_id, payload)
					VALUES (?, ?, CAST(? AS JSONB))
					""", eventType, aggregateId, payload);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not serialize the outbox event.", exception);
		}
	}

	public List<OutboxEvent> findLatestForOwner(long ownerId, int limit) {
		return jdbcTemplate.query("""
				SELECT o.id, o.event_type, o.aggregate_id, o.payload::text, o.created_at, o.published_at
				FROM outbox_events o
				JOIN transactions t ON t.id = o.aggregate_id
				WHERE EXISTS (
				    SELECT 1 FROM accounts a
				    WHERE a.user_id = ? AND (a.id = t.from_account_id OR a.id = t.to_account_id)
				)
				ORDER BY o.id DESC
				LIMIT ?
				""", this::mapEvent, ownerId, limit);
	}

	public List<OutboxEvent> lockUnpublished(int limit) {
		return jdbcTemplate.query("""
				SELECT id, event_type, aggregate_id, payload::text, created_at, published_at
				FROM outbox_events
				WHERE published_at IS NULL
				ORDER BY id
				LIMIT ?
				FOR UPDATE SKIP LOCKED
				""", this::mapEvent, limit);
	}

	public void markPublished(long id, Instant publishedAt) {
		int updated = jdbcTemplate.update(
				"UPDATE outbox_events SET published_at = ? WHERE id = ? AND published_at IS NULL",
				Timestamp.from(publishedAt),
				id);
		if (updated != 1) {
			throw new IllegalStateException("Outbox event was not marked as published: " + id);
		}
	}

	private OutboxEvent mapEvent(java.sql.ResultSet resultSet, int rowNumber) throws java.sql.SQLException {
		Timestamp publishedAt = resultSet.getTimestamp("published_at");
		return new OutboxEvent(
				resultSet.getLong("id"),
				resultSet.getString("event_type"),
				resultSet.getLong("aggregate_id"),
				resultSet.getString("payload"),
				resultSet.getTimestamp("created_at").toInstant(),
				publishedAt == null ? null : publishedAt.toInstant());
	}

	public record OutboxEvent(
			long id,
			String eventType,
			long aggregateId,
			String payload,
			Instant createdAt,
			Instant publishedAt) {
	}
}
