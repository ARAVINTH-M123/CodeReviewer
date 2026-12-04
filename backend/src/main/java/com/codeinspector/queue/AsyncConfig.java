package com.codeinspector.queue;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Thread-pool and scheduling configuration for asynchronous analysis
 * processing and periodic maintenance (stuck-job sweeper).
 */
@Configuration
@EnableScheduling
public class AsyncConfig {

	/**
	 * Dedicated executor for the in-process queue mode (local development
	 * and tests). Only registered when the in-process mode is selected.
	 */
	@Bean(name = "analysisExecutor")
	@ConditionalOnProperty(name = "app.async.mode", havingValue = "in-process")
	public ThreadPoolTaskExecutor analysisExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(2);
		executor.setMaxPoolSize(4);
		executor.setQueueCapacity(100);
		executor.setThreadNamePrefix("analysis-");
		executor.setWaitForTasksToCompleteOnShutdown(true);
		executor.setAwaitTerminationSeconds(30);
		executor.initialize();
		return executor;
	}
}
