package com.ansh.ledger_service.messaging;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ansh.ledger_service.repository.OutboxEventRepository;
import com.ansh.ledger_service.repository.OutboxEventRepository.OutboxEvent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class OutboxPublisherTests {

	@Test
	void doesNotMarkAnEventPublishedWhenTheBrokerNacksIt() {
		OutboxEventRepository repository = mock(OutboxEventRepository.class);
		RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
		OutboxEvent event = event();
		when(repository.lockUnpublished(10)).thenReturn(List.of(event));
		doAnswer(invocation -> {
			CorrelationData correlation = invocation.getArgument(3);
			correlation.getFuture().complete(new CorrelationData.Confirm(false, "broker unavailable"));
			return null;
		}).when(rabbitTemplate).convertAndSend(
				anyString(),
				any(Object.class),
				any(MessagePostProcessor.class),
				any(CorrelationData.class));

		OutboxPublisher publisher = new OutboxPublisher(repository, rabbitTemplate, "ledger-events", 10, 100);

		assertThrows(IllegalStateException.class, publisher::publishBatch);
		verify(repository, never()).markPublished(anyLong(), any(Instant.class));
	}

	@Test
	void doesNotMarkAnEventPublishedWhenTheBrokerConfirmationTimesOut() {
		OutboxEventRepository repository = mock(OutboxEventRepository.class);
		RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
		when(repository.lockUnpublished(10)).thenReturn(List.of(event()));

		OutboxPublisher publisher = new OutboxPublisher(repository, rabbitTemplate, "ledger-events", 10, 0);

		assertThrows(IllegalStateException.class, publisher::publishBatch);
		verify(repository, never()).markPublished(anyLong(), any(Instant.class));
	}

	private OutboxEvent event() {
		return new OutboxEvent(42L, "TRANSFER", 17L, "{\"id\":17}", Instant.now(), null);
	}
}
