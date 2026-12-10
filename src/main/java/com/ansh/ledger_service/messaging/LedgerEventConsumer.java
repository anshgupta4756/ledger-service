package com.ansh.ledger_service.messaging;

import com.ansh.ledger_service.repository.ProcessedOutboxEventRepository;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LedgerEventConsumer {

	private static final Logger logger = LoggerFactory.getLogger(LedgerEventConsumer.class);

	private final ProcessedOutboxEventRepository processedEvents;

	public LedgerEventConsumer(ProcessedOutboxEventRepository processedEvents) {
		this.processedEvents = processedEvents;
	}

	@RabbitListener(queues = "${ledger.outbox.queue}")
	@Transactional
	public void consume(Message message) {
		String messageId = message.getMessageProperties().getMessageId();
		long eventId;
		try {
			eventId = Long.parseLong(messageId);
		} catch (RuntimeException exception) {
			throw new AmqpRejectAndDontRequeueException("Outbox message id is invalid.", exception);
		}
		if (processedEvents.markProcessed(eventId)) {
			logger.info("Consumed ledger outbox event {}.", eventId);
		}
	}
}
