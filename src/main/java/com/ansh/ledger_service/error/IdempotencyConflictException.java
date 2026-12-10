package com.ansh.ledger_service.error;

public class IdempotencyConflictException extends RuntimeException {

	public IdempotencyConflictException() {
		super("Idempotency-Key was already used with a different request.");
	}
}
