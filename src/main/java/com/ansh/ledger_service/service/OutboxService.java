package com.ansh.ledger_service.service;

import com.ansh.ledger_service.api.dto.OutboxEventResponse;
import com.ansh.ledger_service.repository.OutboxEventRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxService {

	private final OutboxEventRepository repository;

	public OutboxService(OutboxEventRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public List<OutboxEventResponse> latest(long ownerId, int limit) {
		if (limit < 1 || limit > 100) {
			throw new com.ansh.ledger_service.error.InvalidRequestException("Limit must be between 1 and 100.");
		}
		return repository.findLatestForOwner(ownerId, limit).stream()
				.map(event -> new OutboxEventResponse(
						event.id(),
						event.eventType(),
						event.aggregateId(),
						event.payload(),
						event.createdAt(),
						event.publishedAt(),
						event.publishedAt() != null))
				.toList();
	}
}
