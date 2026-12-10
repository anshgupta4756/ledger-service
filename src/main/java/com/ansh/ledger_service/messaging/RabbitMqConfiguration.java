package com.ansh.ledger_service.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitMqConfiguration {

	@Bean
	public Queue ledgerEventsQueue(@Value("${ledger.outbox.queue}") String queueName) {
		return QueueBuilder.durable(queueName).build();
	}
}
