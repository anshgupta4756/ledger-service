package com.ansh.ledger_service.error;

public class InsufficientFundsException extends RuntimeException {

	public InsufficientFundsException() {
		super("Insufficient funds.");
	}
}
