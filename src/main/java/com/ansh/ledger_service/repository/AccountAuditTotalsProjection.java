package com.ansh.ledger_service.repository;

import java.math.BigDecimal;

public interface AccountAuditTotalsProjection {

	BigDecimal getTotalDebits();

	BigDecimal getTotalCredits();
}
