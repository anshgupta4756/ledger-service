package com.ansh.ledger_service.error;

public class ConcurrencyDemoBusyException extends RuntimeException {

	public ConcurrencyDemoBusyException() {
		super("Another concurrency demo is already running. Try again shortly.");
	}
}
