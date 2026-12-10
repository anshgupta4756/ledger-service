package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.domain.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
}
