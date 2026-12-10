package com.ansh.ledger_service.api.dto;

import jakarta.validation.constraints.Positive;

public record TransferRequest(long fromAccountId, long toAccountId, @Positive long amount) {
}
