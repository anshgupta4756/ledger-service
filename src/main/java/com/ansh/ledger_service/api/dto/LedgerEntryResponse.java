package com.ansh.ledger_service.api.dto;

import com.ansh.ledger_service.domain.EntryType;
import java.time.Instant;

public record LedgerEntryResponse(long id, long transactionId, EntryType type, long amount, Instant createdAt) {
}
