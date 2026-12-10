package com.ansh.ledger_service.api.dto;

public record ConcurrencyDemoResponse(
		int succeeded,
		int rejected,
		int failed,
		long elapsedMs,
		AuditResponse audit) {
}
