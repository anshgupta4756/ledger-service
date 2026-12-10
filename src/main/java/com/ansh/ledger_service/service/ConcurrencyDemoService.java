package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.AuditResponse;
import com.ansh.ledger_service.api.dto.ConcurrencyDemoRequest;
import com.ansh.ledger_service.api.dto.ConcurrencyDemoResponse;
import com.ansh.ledger_service.api.dto.TransferRequest;
import com.ansh.ledger_service.error.InsufficientFundsException;
import com.ansh.ledger_service.error.ConcurrencyDemoBusyException;
import com.ansh.ledger_service.error.InvalidRequestException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ConcurrencyDemoService {

	private static final Logger logger = LoggerFactory.getLogger(ConcurrencyDemoService.class);
	private static final int MAX_TASKS = 500;
	private static final int MAX_WORKERS = 32;

	private final IdempotentLedgerService ledgerService;
	private final AuditService auditService;
	private final ExecutorService executor;
	private final Semaphore runPermit = new Semaphore(1);

	public ConcurrencyDemoService(
			IdempotentLedgerService ledgerService,
			AuditService auditService,
			ExecutorService concurrencyDemoExecutor) {
		this.ledgerService = ledgerService;
		this.auditService = auditService;
		this.executor = concurrencyDemoExecutor;
	}

	public ConcurrencyDemoResponse run(long ownerId, ConcurrencyDemoRequest request) {
		if (request.count() < 1 || request.count() > MAX_TASKS) {
			throw new InvalidRequestException("Concurrent request count must be between 1 and 500.");
		}
		if (request.fromAccountId() == request.toAccountId()) {
			throw new InvalidRequestException("Source and destination accounts must differ.");
		}
		TransferRequest transfer = new TransferRequest(
				request.fromAccountId(), request.toAccountId(), request.amount());
		ledgerService.validateTransferOwnership(ownerId, transfer);

		if (!runPermit.tryAcquire()) {
			throw new ConcurrencyDemoBusyException();
		}
		int workerCount = Math.min(request.count(), MAX_WORKERS);
		CountDownLatch ready = new CountDownLatch(workerCount);
		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger readyWorkers = new AtomicInteger();
		List<Future<Outcome>> results = new ArrayList<>(request.count());
		try {
			for (int index = 0; index < request.count(); index++) {
				results.add(executor.submit(
						() -> executeTransfer(ownerId, transfer, ready, start, readyWorkers, workerCount)));
			}
			if (!ready.await(10, TimeUnit.SECONDS)) {
				results.forEach(result -> result.cancel(true));
				throw new IllegalStateException("Concurrency demo workers did not become ready.");
			}
			long startedAt = System.nanoTime();
			start.countDown();
			int succeeded = 0;
			int rejected = 0;
			int failed = 0;
			for (Future<Outcome> result : results) {
				switch (result.get()) {
					case SUCCEEDED -> succeeded++;
					case INSUFFICIENT_FUNDS -> rejected++;
					case FAILED -> failed++;
				}
			}
			long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
			AuditResponse audit = auditService.audit(ownerId);
			return new ConcurrencyDemoResponse(succeeded, rejected, failed, elapsedMs, audit);
		} catch (InterruptedException exception) {
			results.forEach(result -> result.cancel(true));
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Concurrency demo was interrupted.", exception);
		} catch (ExecutionException exception) {
			results.forEach(result -> result.cancel(true));
			throw new IllegalStateException("Concurrency demo task failed unexpectedly.", exception.getCause());
		} finally {
			start.countDown();
			runPermit.release();
		}
	}

	private Outcome executeTransfer(
			long ownerId,
			TransferRequest request,
			CountDownLatch ready,
			CountDownLatch start,
			AtomicInteger readyWorkers,
			int workerCount) {
		if (readyWorkers.incrementAndGet() <= workerCount) {
			ready.countDown();
		}
		try {
			start.await();
			ledgerService.transfer(ownerId, UUID.randomUUID().toString(), request);
			return Outcome.SUCCEEDED;
		} catch (InsufficientFundsException exception) {
			return Outcome.INSUFFICIENT_FUNDS;
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Transfer task was interrupted.", exception);
		} catch (RuntimeException exception) {
			logger.error("Concurrent demo transfer failed.", exception);
			return Outcome.FAILED;
		}
	}

	private enum Outcome {
		SUCCEEDED,
		INSUFFICIENT_FUNDS,
		FAILED
	}
}
