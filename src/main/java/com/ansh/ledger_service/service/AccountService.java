package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.AccountResponse;
import com.ansh.ledger_service.api.dto.CreateAccountRequest;
import com.ansh.ledger_service.api.dto.LedgerEntryResponse;
import com.ansh.ledger_service.domain.Account;
import com.ansh.ledger_service.domain.AccountType;
import com.ansh.ledger_service.domain.AppUser;
import com.ansh.ledger_service.error.AccountNotFoundException;
import com.ansh.ledger_service.error.InvalidRequestException;
import com.ansh.ledger_service.repository.AccountRepository;
import com.ansh.ledger_service.repository.AppUserRepository;
import com.ansh.ledger_service.repository.LedgerEntryRepository;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

	private final AccountRepository accountRepository;
	private final AppUserRepository appUserRepository;
	private final LedgerEntryRepository ledgerEntryRepository;

	public AccountService(
			AccountRepository accountRepository,
			AppUserRepository appUserRepository,
			LedgerEntryRepository ledgerEntryRepository) {
		this.accountRepository = accountRepository;
		this.appUserRepository = appUserRepository;
		this.ledgerEntryRepository = ledgerEntryRepository;
	}

	@Transactional
	public AccountResponse create(CreateAccountRequest request, long ownerId) {
		AppUser owner = appUserRepository.findById(ownerId)
				.orElseThrow(() -> new AccountNotFoundException(ownerId));
		Account account = accountRepository.save(
				new Account(request.name().trim(), AccountType.CUSTOMER, 0, Instant.now(), owner));
		return toResponse(account);
	}

	@Transactional(readOnly = true)
	public java.util.List<AccountResponse> list(long ownerId) {
		return accountRepository.findAllByOwner_IdOrderByIdDesc(ownerId).stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public AccountResponse get(long accountId, long ownerId) {
		validateAccountId(accountId);
		return accountRepository.findByIdAndOwner_Id(accountId, ownerId)
				.map(this::toResponse)
				.orElseThrow(() -> new AccountNotFoundException(accountId));
	}

	@Transactional(readOnly = true)
	public Page<LedgerEntryResponse> ledger(long accountId, long ownerId, Pageable pageable) {
		validateAccountId(accountId);
		if (!accountRepository.existsByIdAndOwner_Id(accountId, ownerId)) {
			throw new AccountNotFoundException(accountId);
		}
		return ledgerEntryRepository.findByAccount_Id(accountId, pageable)
				.map(entry -> new LedgerEntryResponse(
						entry.getId(),
						entry.getTransaction().getId(),
						entry.getType(),
						entry.getAmount(),
						entry.getCreatedAt()));
	}

	private void validateAccountId(long accountId) {
		if (accountId <= 0) {
			throw new InvalidRequestException("Account id must be greater than zero.");
		}
	}

	private AccountResponse toResponse(Account account) {
		return new AccountResponse(
				account.getId(),
				account.getName(),
				account.getType(),
				account.getBalance(),
				account.getCreatedAt());
	}
}
