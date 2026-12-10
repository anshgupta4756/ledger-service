package com.ansh.ledger_service.messaging;

import com.ansh.ledger_service.repository.OutboxEventRepository;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.time.Instant;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {

	private final OutboxEventRepository repository;
	private final RabbitTemplate rabbitTemplate;
	private final String queueName;
	private final int batchSize;
	private final long confirmTimeoutMs;

	public OutboxPublisher(
			OutboxEventRepository repository,
			RabbitTemplate rabbitTemplate,
			@Value("${ledger.outbox.queue}") String queueName,
			@Value("${ledger.outbox.batch-size:25}") int batchSize,
			@Value("${ledger.outbox.confirm-timeout-ms:5000}") long confirmTimeoutMs) {
		this.repository = repository;
		this.rabbitTemplate = rabbitTemplate;
		this.queueName = queueName;
		this.batchSize = batchSize;
		this.confirmTimeoutMs = confirmTimeoutMs;
	}

	@Scheduled(fixedDelayString = "${ledger.outbox.poll-interval-ms:1000}")
	@Transactional
	public void publishBatch() {
		for (OutboxEventRepository.OutboxEvent event : repository.lockUnpublished(batchSize)) {
			CorrelationData correlation = new CorrelationData(Long.toString(event.id()));
			rabbitTemplate.convertAndSend(queueName, event.payload(), message -> {
				message.getMessageProperties().setMessageId(Long.toString(event.id()));
				message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
				return message;
			}, correlation);
			confirmPublished(event, correlation);
			repository.markPublished(event.id(), Instant.now());
		}
	}

	private void confirmPublished(OutboxEventRepository.OutboxEvent event, CorrelationData correlation) {
		try {
			CorrelationData.Confirm confirm = correlation.getFuture().get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
			if (!confirm.ack()) {
				throw new IllegalStateException(
						"RabbitMQ rejected outbox event " + event.id() + ": " + confirm.reason());
			}
			ReturnedMessage returned = correlation.getReturned();
			if (returned != null) {
				throw new IllegalStateException(
						"RabbitMQ could not route outbox event " + event.id() + ": " + returned.getReplyText());
			}
		} catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Waiting for RabbitMQ publisher confirmation was interrupted.", exception);
		} catch (ExecutionException | TimeoutException exception) {
			throw new IllegalStateException("RabbitMQ did not confirm outbox event " + event.id() + ".", exception);
		}
	}
}
