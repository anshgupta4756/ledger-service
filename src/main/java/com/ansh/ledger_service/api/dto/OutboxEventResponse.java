package com.ansh.ledger_service.api.dto;

import java.time.Instant;

public record OutboxEventResponse(
		long id,
		String eventType,
		long aggregateId,
		String payload,
		Instant createdAt,
		Instant publishedAt,
		boolean published) {
}
