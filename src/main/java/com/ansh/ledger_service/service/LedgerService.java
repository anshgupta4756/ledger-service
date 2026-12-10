package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.DepositRequest;
import com.ansh.ledger_service.api.dto.LedgerEntryResponse;
import com.ansh.ledger_service.api.dto.TransactionResponse;
import com.ansh.ledger_service.api.dto.TransferRequest;
import com.ansh.ledger_service.domain.Account;
import com.ansh.ledger_service.domain.EntryType;
import com.ansh.ledger_service.domain.LedgerEntry;
import com.ansh.ledger_service.domain.Transaction;
import com.ansh.ledger_service.domain.TransactionType;
import com.ansh.ledger_service.error.AccountNotFoundException;
import com.ansh.ledger_service.error.InsufficientFundsException;
import com.ansh.ledger_service.error.InvalidRequestException;
import com.ansh.ledger_service.repository.AccountRepository;
import com.ansh.ledger_service.repository.IdempotencyKeyRepository;
import com.ansh.ledger_service.repository.LedgerEntryRepository;
import com.ansh.ledger_service.repository.OutboxEventRepository;
import com.ansh.ledger_service.repository.TransactionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

	private static final long SYSTEM_ACCOUNT_ID = 1;

	private final AccountRepository accountRepository;
	private final TransactionRepository transactionRepository;
	private final LedgerEntryRepository ledgerEntryRepository;
	private final IdempotencyKeyRepository idempotencyKeyRepository;
	private final OutboxEventRepository outboxEventRepository;

	public LedgerService(
			AccountRepository accountRepository,
			TransactionRepository transactionRepository,
			LedgerEntryRepository ledgerEntryRepository,
			IdempotencyKeyRepository idempotencyKeyRepository,
			OutboxEventRepository outboxEventRepository) {
		this.accountRepository = accountRepository;
		this.transactionRepository = transactionRepository;
		this.ledgerEntryRepository = ledgerEntryRepository;
		this.idempotencyKeyRepository = idempotencyKeyRepository;
		this.outboxEventRepository = outboxEventRepository;
	}

	@Transactional
	public TransactionResponse deposit(DepositRequest request, String idempotencyKey, String requestHash) {
		validateAccountId(request.accountId());
		validateAmount(request.amount());
		if (request.accountId() == SYSTEM_ACCOUNT_ID) {
			throw new InvalidRequestException("Deposits cannot target the SYSTEM account.");
		}

		Map<Long, Account> accounts = lockAccounts(SYSTEM_ACCOUNT_ID, request.accountId());
		Account system = accounts.get(SYSTEM_ACCOUNT_ID);
		Account recipient = accounts.get(request.accountId());

		if (system == null) {
			throw new InvalidRequestException("SYSTEM account is not configured.");
		}
		if (recipient == null) {
			throw new AccountNotFoundException(request.accountId());
		}

		try {
			system.debit(request.amount());
			recipient.credit(request.amount());
		} catch (ArithmeticException exception) {
			throw new InvalidRequestException("Amount exceeds the supported balance range.");
		}

		Instant now = Instant.now();
		Transaction transaction = transactionRepository.save(
				new Transaction(TransactionType.DEPOSIT, request.amount(), system, recipient, now));
		List<LedgerEntry> entries = ledgerEntryRepository.saveAll(List.of(
				new LedgerEntry(transaction, system, EntryType.DEBIT, request.amount(), now),
				new LedgerEntry(transaction, recipient, EntryType.CREDIT, request.amount(), now)));
		TransactionResponse response = toResponse(transaction, entries);
		outboxEventRepository.insert("DEPOSIT", transaction.getId(), response);
		idempotencyKeyRepository.insert(idempotencyKey, requestHash, 201, response);
		return response;
	}

	@Transactional
	public TransactionResponse transfer(TransferRequest request, String idempotencyKey, String requestHash) {
		validateAccountId(request.fromAccountId());
		validateAccountId(request.toAccountId());
		validateAmount(request.amount());
		if (request.fromAccountId() == request.toAccountId()) {
			throw new InvalidRequestException("Source and destination accounts must differ.");
		}
		if (request.fromAccountId() == SYSTEM_ACCOUNT_ID || request.toAccountId() == SYSTEM_ACCOUNT_ID) {
			throw new InvalidRequestException("The SYSTEM account cannot be used in transfers.");
		}

		Map<Long, Account> accounts = lockAccounts(request.fromAccountId(), request.toAccountId());
		Account source = accounts.get(request.fromAccountId());
		Account destination = accounts.get(request.toAccountId());
		if (source == null) {
			throw new AccountNotFoundException(request.fromAccountId());
		}
		if (destination == null) {
			throw new AccountNotFoundException(request.toAccountId());
		}
		if (source.getBalance() < request.amount()) {
			throw new InsufficientFundsException();
		}

		try {
			source.debit(request.amount());
			destination.credit(request.amount());
		} catch (ArithmeticException exception) {
			throw new InvalidRequestException("Amount exceeds the supported balance range.");
		}

		Instant now = Instant.now();
		Transaction transaction = transactionRepository.save(
				new Transaction(TransactionType.TRANSFER, request.amount(), source, destination, now));
		List<LedgerEntry> entries = ledgerEntryRepository.saveAll(List.of(
				new LedgerEntry(transaction, source, EntryType.DEBIT, request.amount(), now),
				new LedgerEntry(transaction, destination, EntryType.CREDIT, request.amount(), now)));
		TransactionResponse response = toResponse(transaction, entries);
		outboxEventRepository.insert("TRANSFER", transaction.getId(), response);
		idempotencyKeyRepository.insert(idempotencyKey, requestHash, 201, response);
		return response;
	}

	private Map<Long, Account> lockAccounts(long firstId, long secondId) {
		// All balance changes acquire account locks in ascending order to avoid transfer deadlocks.
		List<Account> locked = new ArrayList<>(2);
		LongStream.of(firstId, secondId).distinct().sorted()
				.forEach(id -> accountRepository.findByIdForUpdate(id).ifPresent(locked::add));
		return locked.stream().collect(java.util.stream.Collectors.toMap(Account::getId, account -> account));
	}

	private void validateAmount(long amount) {
		if (amount <= 0) {
			throw new InvalidRequestException("Amount must be greater than zero.");
		}
	}

	private void validateAccountId(long accountId) {
		if (accountId <= 0) {
			throw new InvalidRequestException("Account ids must be greater than zero.");
		}
	}

	private TransactionResponse toResponse(Transaction transaction, List<LedgerEntry> entries) {
		List<LedgerEntryResponse> entryResponses = entries.stream()
				.map(entry -> new LedgerEntryResponse(
						entry.getId(),
						transaction.getId(),
						entry.getType(),
						entry.getAmount(),
						entry.getCreatedAt()))
				.toList();
		return new TransactionResponse(
				transaction.getId(),
				transaction.getType(),
				transaction.getAmount(),
				transaction.getFromAccount().getId(),
				transaction.getToAccount().getId(),
				transaction.getCreatedAt(),
				entryResponses);
	}
}
