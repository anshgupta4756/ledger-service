package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.domain.LedgerEntry;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

	Page<LedgerEntry> findByAccount_Id(long accountId, Pageable pageable);

	@Query(value = """
			SELECT a.id AS "accountId",
			       a.name AS "accountName",
			       a.account_type AS "accountType",
			       a.balance AS "storedBalance",
			       COALESCE(SUM(CASE WHEN le.entry_type = 'DEBIT' THEN le.amount ELSE 0 END), 0) AS "totalDebits",
			       COALESCE(SUM(CASE WHEN le.entry_type = 'CREDIT' THEN le.amount ELSE 0 END), 0) AS "totalCredits"
			FROM accounts a
			LEFT JOIN ledger_entries le ON le.account_id = a.id
			WHERE a.user_id = :ownerId
			GROUP BY a.id, a.name, a.account_type, a.balance
			ORDER BY a.id
			""", nativeQuery = true)
	List<AccountAuditProjection> auditBalancesForOwner(@Param("ownerId") long ownerId);

	@Query(value = """
			SELECT COALESCE(SUM(CASE WHEN le.entry_type = 'DEBIT' THEN le.amount ELSE 0 END), 0) AS "totalDebits",
			       COALESCE(SUM(CASE WHEN le.entry_type = 'CREDIT' THEN le.amount ELSE 0 END), 0) AS "totalCredits"
			FROM ledger_entries le
			JOIN transactions t ON t.id = le.transaction_id
			WHERE EXISTS (
			    SELECT 1 FROM accounts own
			    WHERE own.user_id = :ownerId
			      AND (own.id = t.from_account_id OR own.id = t.to_account_id)
			)
			""", nativeQuery = true)
	AccountAuditTotalsProjection auditTotalsForOwner(@Param("ownerId") long ownerId);
}
