package com.codeinspector.queue;

/**
 * Abstraction over the asynchronous job queue. Two implementations exist:
 * RabbitMQ (production, default) and an in-process executor (local
 * development and tests without a broker). The selected mode is an explicit
 * configuration choice (app.async.mode); there is no silent fallback.
 */
public interface AnalysisJobQueue {

	void enqueue(Long jobId);

	default boolean isAsync() {
		return true;
	}
}
