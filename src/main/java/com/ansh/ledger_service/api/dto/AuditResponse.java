package com.ansh.ledger_service.api.dto;

import java.util.List;

public record AuditResponse(
		long totalDebits,
		long totalCredits,
		boolean debitsEqualCredits,
		List<AccountBalanceDiscrepancy> balanceDiscrepancies) {
}
