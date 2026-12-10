package com.ansh.ledger_service.repository;

import com.ansh.ledger_service.domain.Account;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

	List<Account> findAllByOwner_IdOrderByIdDesc(long ownerId);

	Optional<Account> findByIdAndOwner_Id(long accountId, long ownerId);

	boolean existsByIdAndOwner_Id(long accountId, long ownerId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from Account a where a.id = :id")
	Optional<Account> findByIdForUpdate(@Param("id") long id);
}
