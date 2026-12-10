package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.api.dto.TransactionResponse;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class IdempotencyKeyRepository {

	private final JdbcTemplate jdbcTemplate;
	private final JsonMapper jsonMapper;

	public IdempotencyKeyRepository(JdbcTemplate jdbcTemplate, JsonMapper jsonMapper) {
		this.jdbcTemplate = jdbcTemplate;
		this.jsonMapper = jsonMapper;
	}

	public void insert(String key, String requestHash, int responseStatus, TransactionResponse response) {
		try {
			String responseBody = jsonMapper.writeValueAsString(response);
			jdbcTemplate.update("""
					INSERT INTO idempotency_keys
						(idempotency_key, request_hash, response_status, response_body)
					VALUES (?, ?, ?, CAST(? AS JSONB))
					""", key, requestHash, responseStatus, responseBody);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not serialize the idempotent response.", exception);
		}
	}

	public Optional<SavedResponse> findByKey(String key) {
		return jdbcTemplate.query("""
				SELECT request_hash, response_status, response_body::text
				FROM idempotency_keys
				WHERE idempotency_key = ?
				""",
				(resultSet, rowNumber) -> new SavedResponse(
						resultSet.getString(1),
						resultSet.getInt(2),
						resultSet.getString(3)),
				key).stream().findFirst();
	}

	public TransactionResponse deserialize(String responseBody) {
		try {
			return jsonMapper.readValue(responseBody, TransactionResponse.class);
		} catch (JacksonException exception) {
			throw new IllegalStateException("Could not deserialize the saved idempotent response.", exception);
		}
	}

	public record SavedResponse(String requestHash, int responseStatus, String responseBody) {
	}
}
