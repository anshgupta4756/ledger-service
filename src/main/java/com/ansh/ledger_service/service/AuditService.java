package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.AccountBalanceDiscrepancy;
import com.ansh.ledger_service.api.dto.AuditResponse;
import com.ansh.ledger_service.domain.AccountType;
import com.ansh.ledger_service.repository.AccountAuditProjection;
import com.ansh.ledger_service.repository.AccountAuditTotalsProjection;
import com.ansh.ledger_service.repository.LedgerEntryRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

	private final LedgerEntryRepository ledgerEntryRepository;

	public AuditService(LedgerEntryRepository ledgerEntryRepository) {
		this.ledgerEntryRepository = ledgerEntryRepository;
	}

	@Transactional(readOnly = true)
	public AuditResponse audit(long ownerId) {
		List<AccountBalanceDiscrepancy> discrepancies = new ArrayList<>();

		for (AccountAuditProjection row : ledgerEntryRepository.auditBalancesForOwner(ownerId)) {
			long credits = exactLong(row.getTotalCredits());
			long debits = exactLong(row.getTotalDebits());
			long ledgerBalance = Math.subtractExact(credits, debits);
			if (row.getStoredBalance() != ledgerBalance) {
				discrepancies.add(new AccountBalanceDiscrepancy(
						row.getAccountId(),
						row.getAccountName(),
						AccountType.valueOf(row.getAccountType()),
						row.getStoredBalance(),
						ledgerBalance));
			}
		}

		AccountAuditTotalsProjection totals = ledgerEntryRepository.auditTotalsForOwner(ownerId);
		long totalDebits = exactLong(totals.getTotalDebits());
		long totalCredits = exactLong(totals.getTotalCredits());
		return new AuditResponse(totalDebits, totalCredits, totalDebits == totalCredits, discrepancies);
	}

	private long exactLong(BigDecimal value) {
		return value.longValueExact();
	}
}
