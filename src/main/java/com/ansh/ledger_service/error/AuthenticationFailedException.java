package com.ansh.ledger_service.error;

public class AuthenticationFailedException extends RuntimeException {

	public AuthenticationFailedException() {
		super("Email or password is incorrect.");
	}
}
