package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.PaymentWebhookRequest;
import com.ansh.ledger_service.api.dto.PaymentWebhookResponse;
import com.ansh.ledger_service.error.IdempotencyConflictException;
import com.ansh.ledger_service.error.InvalidRequestException;
import com.ansh.ledger_service.error.InvalidWebhookSignatureException;
import com.ansh.ledger_service.repository.WebhookEventRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class WebhookService {

	private final String secret;
	private final JsonMapper jsonMapper;
	private final Validator validator;
	private final WebhookEventProcessor eventProcessor;
	private final WebhookEventRepository webhookEventRepository;

	public WebhookService(
			@Value("${ledger.webhook.secret:}") String secret,
			JsonMapper jsonMapper,
			Validator validator,
			WebhookEventProcessor eventProcessor,
			WebhookEventRepository webhookEventRepository) {
		this.secret = secret;
		this.jsonMapper = jsonMapper;
		this.validator = validator;
		this.eventProcessor = eventProcessor;
		this.webhookEventRepository = webhookEventRepository;
	}

	public PaymentWebhookResponse handle(String rawBody, String signature) {
		verifySignature(rawBody, signature);
		PaymentWebhookRequest request = parseRequest(rawBody);
		if (request == null) {
			throw new InvalidRequestException("Request body is invalid.");
		}
		Set<ConstraintViolation<PaymentWebhookRequest>> violations = validator.validate(request);
		if (!violations.isEmpty()) {
			throw new InvalidRequestException(violations.iterator().next().getMessage());
		}
		String requestHash = hash(
				request.eventId() + "\n" + request.accountId() + "\n" + request.amount() + "\n" + request.status());
		try {
			return eventProcessor.process(request, requestHash);
		} catch (DataIntegrityViolationException exception) {
			return resolveDuplicate(exception, request, requestHash);
		}
	}

	private PaymentWebhookResponse resolveDuplicate(
			DataIntegrityViolationException exception,
			PaymentWebhookRequest request,
			String requestHash) {
		if (!isUniqueViolation(exception)) {
			throw exception;
		}
		WebhookEventRepository.SavedWebhook saved = webhookEventRepository.findByEventId(request.eventId())
				.orElseThrow(() -> exception);
		if (!MessageDigest.isEqual(
				saved.requestHash().getBytes(StandardCharsets.US_ASCII),
				requestHash.getBytes(StandardCharsets.US_ASCII))) {
			throw new IdempotencyConflictException();
		}
		return webhookEventRepository.deserialize(saved.responseBody());
	}

	private void verifySignature(String rawBody, String signature) {
		if (secret.isBlank()) {
			throw new IllegalStateException("LEDGER_WEBHOOK_SECRET is not configured.");
		}
		if (signature == null) {
			throw new InvalidWebhookSignatureException();
		}
		String supplied = signature.startsWith("sha256=") ? signature.substring(7) : signature;
		byte[] expected = hmac(rawBody);
		byte[] actual;
		try {
			actual = HexFormat.of().parseHex(supplied);
		} catch (IllegalArgumentException exception) {
			throw new InvalidWebhookSignatureException();
		}
		if (!MessageDigest.isEqual(expected, actual)) {
			throw new InvalidWebhookSignatureException();
		}
	}

	private byte[] hmac(String rawBody) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return mac.doFinal(rawBody.getBytes(StandardCharsets.UTF_8));
		} catch (java.security.GeneralSecurityException exception) {
			throw new IllegalStateException("HMAC-SHA256 is not available.", exception);
		}
	}

	private PaymentWebhookRequest parseRequest(String rawBody) {
		try {
			return jsonMapper.readValue(rawBody, PaymentWebhookRequest.class);
		} catch (JacksonException exception) {
			throw new InvalidRequestException("Request body is invalid.");
		}
	}

	private String hash(String payload) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(payload.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}

	private boolean isUniqueViolation(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
				return true;
			}
		}
		return false;
	}
}
