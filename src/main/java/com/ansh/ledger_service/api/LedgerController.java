package com.ansh.ledger_service.api;

import com.ansh.ledger_service.api.dto.DepositRequest;
import com.ansh.ledger_service.api.dto.IdempotentTransactionResponse;
import com.ansh.ledger_service.api.dto.TransactionResponse;
import com.ansh.ledger_service.api.dto.TransferRequest;
import com.ansh.ledger_service.service.IdempotentLedgerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LedgerController {

	private final IdempotentLedgerService ledgerService;

	public LedgerController(IdempotentLedgerService ledgerService) {
		this.ledgerService = ledgerService;
	}

	@PostMapping("/deposits")
	public ResponseEntity<TransactionResponse> deposit(
			@AuthenticationPrincipal Jwt jwt,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Valid @RequestBody DepositRequest request) {
		IdempotentTransactionResponse response = ledgerService.deposit(AuthenticatedUser.id(jwt), idempotencyKey, request);
		return ResponseEntity.status(response.statusCode()).body(response.body());
	}

	@PostMapping("/transfers")
	public ResponseEntity<TransactionResponse> transfer(
			@AuthenticationPrincipal Jwt jwt,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Valid @RequestBody TransferRequest request) {
		IdempotentTransactionResponse response = ledgerService.transfer(AuthenticatedUser.id(jwt), idempotencyKey, request);
		return ResponseEntity.status(response.statusCode()).body(response.body());
	}
}
