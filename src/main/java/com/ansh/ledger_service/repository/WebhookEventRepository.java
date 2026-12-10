package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.api.dto.PaymentWebhookResponse;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class WebhookEventRepository {

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;

	public WebhookEventRepository(JdbcTemplate jdbcTemplate, JsonMapper jsonMapper) {
		this.jdbcTemplate = jdbcTemplate;
		this.jsonMapper = jsonMapper;
	}

	public void insert(String eventId, String requestHash, int status, PaymentWebhookResponse response) {
		try {
			jdbcTemplate.update("""
					INSERT INTO webhook_events (event_id, request_hash, response_status, response_body)
					VALUES (?, ?, ?, CAST(? AS JSONB))
					""", eventId, requestHash, status, jsonMapper.writeValueAsString(response));
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not serialize the webhook response.", exception);
		}
	}

	public Optional<SavedWebhook> findByEventId(String eventId) {
		return jdbcTemplate.query("""
				SELECT request_hash, response_status, response_body::text
				FROM webhook_events
				WHERE event_id = ?
				""",
				(resultSet, rowNumber) -> new SavedWebhook(
						resultSet.getString(1),
						resultSet.getInt(2),
						resultSet.getString(3)),
				eventId).stream().findFirst();
	}

	public PaymentWebhookResponse deserialize(String responseBody) {
		try {
			return jsonMapper.readValue(responseBody, PaymentWebhookResponse.class);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not deserialize the saved webhook response.", exception);
		}
	}

	public record SavedWebhook(String requestHash, int responseStatus, String responseBody) {
	}
}
