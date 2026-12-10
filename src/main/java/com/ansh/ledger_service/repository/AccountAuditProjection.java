package com.ansh.ledger_service.repository;

import java.math.BigDecimal;

public interface AccountAuditProjection {

	Long getAccountId();

	String getAccountName();

	String getAccountType();

	Long getStoredBalance();

	BigDecimal getTotalDebits();

	BigDecimal getTotalCredits();
}
