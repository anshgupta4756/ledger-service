package com.ansh.ledger_service.config;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConcurrencyExecutorConfiguration {

	@Bean(destroyMethod = "shutdown")
	ExecutorService concurrencyDemoExecutor() {
		return new ThreadPoolExecutor(
				32,
				32,
				0,
				TimeUnit.MILLISECONDS,
				new ArrayBlockingQueue<>(500),
				new ThreadPoolExecutor.AbortPolicy());
	}
}
