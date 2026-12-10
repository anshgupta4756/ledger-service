package com.ansh.ledger_service.api.dto;

import com.ansh.ledger_service.domain.AccountType;

public record AccountBalanceDiscrepancy(
		long accountId,
		String accountName,
		AccountType accountType,
		long storedBalance,
		long ledgerBalance) {
}
