package com.ansh.ledger_service.api;

import org.springframework.security.oauth2.jwt.Jwt;

public final class AuthenticatedUser {

	private AuthenticatedUser() {
	}

	public static long id(Jwt jwt) {
		try {
			return Long.parseLong(jwt.getSubject());
		} catch (NumberFormatException exception) {
			throw new IllegalStateException("Authenticated user id is invalid.", exception);
		}
	}
}
