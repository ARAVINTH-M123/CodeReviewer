package com.codeinspector.queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.codeinspector.service.AnalysisJobService;

/**
 * RabbitMQ worker for analysis jobs. Retries with exponential back-off are
 * handled by the listener retry interceptor (see the container factory in
 * {@link RabbitTopologyConfig}); when the retries are exhausted the message
 * is rejected and routed to the dead-letter queue through the queue's
 * dead-letter-exchange configuration.
 */
@Component
@ConditionalOnProperty(name = "app.async.mode", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitAnalysisJobListener {

	private static final Logger logger = LoggerFactory.getLogger(RabbitAnalysisJobListener.class);

	private final AnalysisJobService analysisJobService;

	public RabbitAnalysisJobListener(AnalysisJobService analysisJobService) {
		this.analysisJobService = analysisJobService;
	}

	@RabbitListener(queues = RabbitTopologyConfig.QUEUE, containerFactory = "analysisListenerContainerFactory")
	public void onMessage(Long jobId) {
		boolean retry = analysisJobService.execute(jobId);
		if (retry) {
			// Thrown so the retry interceptor replays this message with
			// back-off; exhausted retries are routed to the dead-letter queue.
			logger.info("Analysis job {} failed and will be retried", jobId);
			throw new IllegalStateException("Analysis job " + jobId + " failed; scheduled for retry");
		}
	}

	@RabbitListener(queues = RabbitTopologyConfig.DLQ)
	public void onDeadLetter(Long jobId) {
		logger.error("Analysis job {} was dead-lettered after exhausting all retries", jobId);
		analysisJobService.deadLetter(jobId);
	}
}
