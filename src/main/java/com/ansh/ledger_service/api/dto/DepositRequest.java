package com.ansh.ledger_service.api.dto;

import jakarta.validation.constraints.Positive;

public record DepositRequest(long accountId, @Positive long amount) {
}
