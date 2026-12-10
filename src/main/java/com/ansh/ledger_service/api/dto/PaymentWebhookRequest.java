package com.ansh.ledger_service.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.ansh.ledger_service.domain.WebhookPaymentStatus;

public record PaymentWebhookRequest(
		@NotBlank @Size(max = 255) String eventId,
		@Positive long accountId,
		@Positive long amount,
		@NotNull WebhookPaymentStatus status) {
}
