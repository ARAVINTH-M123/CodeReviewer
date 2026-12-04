package com.codeinspector.queue;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.codeinspector.service.AnalysisJobService;

/**
 * In-process queue implementation for local development and testing without
 * a broker. Jobs execute on the dedicated analysis thread pool with the same
 * retry semantics as the RabbitMQ mode; no job is ever executed on a
 * request thread.
 */
@Component
@ConditionalOnProperty(name = "app.async.mode", havingValue = "in-process")
public class InProcessAnalysisJobQueue implements AnalysisJobQueue {

	private final AnalysisJobService analysisJobService;

	public InProcessAnalysisJobQueue(AnalysisJobService analysisJobService) {
		this.analysisJobService = analysisJobService;
	}

	@Override
	@Async("analysisExecutor")
	public void enqueue(Long jobId) {
		boolean retry;
		int attempts = 0;
		do {
			retry = analysisJobService.execute(jobId);
			if (retry) {
				attempts++;
				try {
					Thread.sleep(3000);
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					return;
				}
			}
		} while (retry && attempts < 10);
	}
}
