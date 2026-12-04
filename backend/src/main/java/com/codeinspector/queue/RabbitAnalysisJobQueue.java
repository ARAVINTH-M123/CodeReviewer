package com.codeinspector.queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Publishes analysis jobs to the RabbitMQ exchange. The message contains
 * only the job id; the worker loads everything else from PostgreSQL, so
 * publishing inside the committed transaction is idempotent.
 */
@Component
@ConditionalOnProperty(name = "app.async.mode", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitAnalysisJobQueue implements AnalysisJobQueue {

	private static final Logger logger = LoggerFactory.getLogger(RabbitAnalysisJobQueue.class);

	private final RabbitTemplate rabbitTemplate;

	public RabbitAnalysisJobQueue(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	@Override
	public void enqueue(Long jobId) {
		rabbitTemplate.convertAndSend(RabbitTopologyConfig.EXCHANGE, RabbitTopologyConfig.ROUTING_KEY, jobId);
		logger.debug("Published analysis job {} to RabbitMQ", jobId);
	}
}
