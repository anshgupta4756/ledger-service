package com.ansh.ledger_service.api.dto;

import com.ansh.ledger_service.domain.WebhookPaymentStatus;

public record PaymentWebhookResponse(
		String eventId,
		WebhookPaymentStatus status,
		boolean accepted,
		TransactionResponse transaction) {
}
