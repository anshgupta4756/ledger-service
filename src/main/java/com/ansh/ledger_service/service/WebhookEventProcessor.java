package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.DepositRequest;
import com.ansh.ledger_service.api.dto.PaymentWebhookRequest;
import com.ansh.ledger_service.api.dto.PaymentWebhookResponse;
import com.ansh.ledger_service.api.dto.TransactionResponse;
import com.ansh.ledger_service.domain.WebhookPaymentStatus;
import com.ansh.ledger_service.repository.WebhookEventRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WebhookEventProcessor {

	private static final int SUCCESS_STATUS = 200;

	private final LedgerService ledgerService;
	private final WebhookEventRepository webhookEventRepository;

	public WebhookEventProcessor(LedgerService ledgerService, WebhookEventRepository webhookEventRepository) {
		this.ledgerService = ledgerService;
		this.webhookEventRepository = webhookEventRepository;
	}

	@Transactional
	public PaymentWebhookResponse process(PaymentWebhookRequest request, String requestHash) {
		TransactionResponse transaction = null;
		if (request.status() == WebhookPaymentStatus.SUCCEEDED) {
			transaction = ledgerService.deposit(
					new DepositRequest(request.accountId(), request.amount()),
					webhookIdempotencyKey(request.eventId()),
					requestHash);
		}
		PaymentWebhookResponse response = new PaymentWebhookResponse(
				request.eventId(), request.status(), true, transaction);
		webhookEventRepository.insert(request.eventId(), requestHash, SUCCESS_STATUS, response);
		return response;
	}

	private String webhookIdempotencyKey(String eventId) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(eventId.getBytes(StandardCharsets.UTF_8));
			return "webhook:" + HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}
}
