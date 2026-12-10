package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.PaymentWebhookResponse;
import com.ansh.ledger_service.service.WebhookService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WebhookController {

	private final WebhookService webhookService;

	public WebhookController(WebhookService webhookService) {
		this.webhookService = webhookService;
	}

	@PostMapping("/webhooks/payments")
	public ResponseEntity<PaymentWebhookResponse> payment(
			@RequestHeader(name = "X-Signature", required = false) String signature,
			@RequestBody String rawBody) {
		return ResponseEntity.status(HttpStatus.OK).body(webhookService.handle(rawBody, signature));
	}
}
