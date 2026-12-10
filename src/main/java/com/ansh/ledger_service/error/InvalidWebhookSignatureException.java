package com.ansh.ledger_service.error;

public class InvalidWebhookSignatureException extends RuntimeException {

	public InvalidWebhookSignatureException() {
		super("Webhook signature is invalid.");
	}
}
