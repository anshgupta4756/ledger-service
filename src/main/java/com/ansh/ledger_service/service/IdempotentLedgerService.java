package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.DepositRequest;
import com.ansh.ledger_service.api.dto.IdempotentTransactionResponse;
import com.ansh.ledger_service.api.dto.TransactionResponse;
import com.ansh.ledger_service.api.dto.TransferRequest;
import com.ansh.ledger_service.error.IdempotencyConflictException;
import com.ansh.ledger_service.error.InvalidRequestException;
import com.ansh.ledger_service.error.AccountNotFoundException;
import com.ansh.ledger_service.repository.AccountRepository;
import com.ansh.ledger_service.repository.IdempotencyKeyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class IdempotentLedgerService {

	private static final int CREATED_STATUS = 201;

	private final LedgerService ledgerService;
	private final IdempotencyKeyRepository idempotencyKeyRepository;
	private final AccountRepository accountRepository;

	public IdempotentLedgerService(
			LedgerService ledgerService,
			IdempotencyKeyRepository idempotencyKeyRepository,
			AccountRepository accountRepository) {
		this.ledgerService = ledgerService;
		this.idempotencyKeyRepository = idempotencyKeyRepository;
		this.accountRepository = accountRepository;
	}

	public IdempotentTransactionResponse deposit(long ownerId, String key, DepositRequest request) {
		String validKey = validateKey(key);
		requireOwned(request.accountId(), ownerId);
		String requestHash = hash("deposit\n" + request.accountId() + "\n" + request.amount());
		try {
			return new IdempotentTransactionResponse(
					CREATED_STATUS,
					ledgerService.deposit(request, validKey, requestHash));
		} catch (DataIntegrityViolationException exception) {
			return resolveDuplicate(exception, validKey, requestHash);
		}
	}

	public IdempotentTransactionResponse transfer(long ownerId, String key, TransferRequest request) {
		String validKey = validateKey(key);
		validateTransferOwnership(ownerId, request);
		String requestHash = hash(
				"transfer\n" + request.fromAccountId() + "\n" + request.toAccountId() + "\n" + request.amount());
		try {
			return new IdempotentTransactionResponse(
					CREATED_STATUS,
					ledgerService.transfer(request, validKey, requestHash));
		} catch (DataIntegrityViolationException exception) {
			return resolveDuplicate(exception, validKey, requestHash);
		}
	}

	public void validateTransferOwnership(long ownerId, TransferRequest request) {
		requireOwned(request.fromAccountId(), ownerId);
		requireOwned(request.toAccountId(), ownerId);
	}

	private void requireOwned(long accountId, long ownerId) {
		if (accountId <= 0) {
			throw new InvalidRequestException("Account ids must be greater than zero.");
		}
		if (!accountRepository.existsByIdAndOwner_Id(accountId, ownerId)) {
			throw new AccountNotFoundException(accountId);
		}
	}

	private IdempotentTransactionResponse resolveDuplicate(
			DataIntegrityViolationException exception,
			String key,
			String requestHash) {
		if (!isUniqueViolation(exception)) {
			throw exception;
		}
		IdempotencyKeyRepository.SavedResponse saved = idempotencyKeyRepository.findByKey(key)
				.orElseThrow(() -> exception);
		if (!MessageDigest.isEqual(
				saved.requestHash().getBytes(StandardCharsets.US_ASCII),
				requestHash.getBytes(StandardCharsets.US_ASCII))) {
			throw new IdempotencyConflictException();
		}
		TransactionResponse response = idempotencyKeyRepository.deserialize(saved.responseBody());
		return new IdempotentTransactionResponse(saved.responseStatus(), response);
	}

	private boolean isUniqueViolation(Throwable exception) {
		for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
				return true;
			}
		}
		return false;
	}

	private String validateKey(String key) {
		if (key == null || key.isBlank() || key.length() > 255) {
			throw new InvalidRequestException("Idempotency-Key must be between 1 and 255 characters.");
		}
		return key.trim();
	}

	private String hash(String payload) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(payload.getBytes(StandardCharsets.UTF_8));
			return java.util.HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}
}
