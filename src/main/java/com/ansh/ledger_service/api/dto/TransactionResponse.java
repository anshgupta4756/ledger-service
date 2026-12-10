package com.ansh.ledger_service.api.dto;

import com.ansh.ledger_service.domain.TransactionType;
import java.time.Instant;
import java.util.List;

public record TransactionResponse(
		long id,
		TransactionType type,
		long amount,
		long fromAccountId,
		long toAccountId,
		Instant createdAt,
		List<LedgerEntryResponse> entries) {
}
