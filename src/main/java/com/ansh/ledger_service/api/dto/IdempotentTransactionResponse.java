package com.ansh.ledger_service.api.dto;

public record IdempotentTransactionResponse(int statusCode, TransactionResponse body) {
}
