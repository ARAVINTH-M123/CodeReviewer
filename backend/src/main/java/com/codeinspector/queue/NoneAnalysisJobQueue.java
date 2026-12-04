package com.codeinspector.queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Disabled queue mode (app.async.mode=none): jobs are persisted but never
 * dispatched. Useful for integration tests that verify persistence and job
 * creation without background execution.
 */
@Component
@ConditionalOnProperty(name = "app.async.mode", havingValue = "none")
public class NoneAnalysisJobQueue implements AnalysisJobQueue {

	private static final Logger logger = LoggerFactory.getLogger(NoneAnalysisJobQueue.class);

	@Override
	public void enqueue(Long jobId) {
		logger.debug("Queue mode is 'none'; analysis job {} remains queued", jobId);
	}

	@Override
	public boolean isAsync() {
		return false;
	}
}
