package com.ansh.ledger_service.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

public record ConcurrencyDemoRequest(
		@Positive long fromAccountId,
		@Positive long toAccountId,
		@Positive long amount,
		@Positive @Max(500) int count) {
}
