package com.ansh.ledger_service.api.dto;

import com.ansh.ledger_service.domain.AccountType;
import java.time.Instant;

public record AccountResponse(long id, String name, AccountType type, long balance, Instant createdAt) {
}
