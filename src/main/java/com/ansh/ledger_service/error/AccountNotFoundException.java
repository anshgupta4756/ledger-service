package com.ansh.ledger_service.error;

public class AccountNotFoundException extends RuntimeException {

	public AccountNotFoundException(long accountId) {
		super("Account " + accountId + " was not found.");
	}
}
