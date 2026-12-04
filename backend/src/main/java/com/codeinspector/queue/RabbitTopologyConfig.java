package com.codeinspector.queue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.codeinspector.analysis.AnalysisProperties;

/**
 * RabbitMQ topology for the analysis pipeline:
 *
 * <pre>
 *   exchange "analysis.exchange" (direct)
 *      -- job.new --> queue "analysis.job.queue"
 *                        (x-dead-letter-exchange = "analysis.dlx")
 *                        (x-dead-letter-routing-key = "job.dead")
 *   exchange "analysis.dlx" (direct)
 *      -- job.dead --> queue "analysis.dlq"
 * </pre>
 */
@Configuration
@ConditionalOnProperty(name = "app.async.mode", havingValue = "rabbitmq", matchIfMissing = true)
public class RabbitTopologyConfig {

        public static final String EXCHANGE = "analysis.exchange";
        public static final String ROUTING_KEY = "job.new";
        public static final String QUEUE = "analysis.job.queue";
        public static final String DLX = "analysis.dlx";
        public static final String DLQ_ROUTING_KEY = "job.dead";
        public static final String DLQ = "analysis.dlq";

        @Bean
        public DirectExchange analysisExchange() {
                return new DirectExchange(EXCHANGE, true, false);
        }

        @Bean
        public Queue analysisJobQueue() {
                return QueueBuilder.durable(QUEUE)
                                .deadLetterExchange(DLX)
                                .deadLetterRoutingKey(DLQ_ROUTING_KEY)
                                .quorum()
                                .build();
        }

        @Bean
        public Binding analysisJobBinding() {
                return BindingBuilder.bind(analysisJobQueue()).to(analysisExchange()).with(ROUTING_KEY);
        }

        @Bean
        public DirectExchange analysisDeadLetterExchange() {
                return new DirectExchange(DLX, true, false);
        }

        @Bean
        public Queue analysisDeadLetterQueue() {
                return QueueBuilder.durable(DLQ).quorum().build();
        }

        @Bean
        public Binding analysisDeadLetterBinding() {
                return BindingBuilder.bind(analysisDeadLetterQueue()).to(analysisDeadLetterExchange()).with(DLQ_ROUTING_KEY);
        }

        @Bean
        public Declarables analysisDeclarables() {
                return new Declarables(
                                analysisExchange(),
                                analysisJobQueue(),
                                analysisJobBinding(),
                                analysisDeadLetterExchange(),
                                analysisDeadLetterQueue(),
                                analysisDeadLetterBinding());
        }

        /**
         * Listener container with exponential back-off retry. Failed analysis
         * jobs are replayed up to the configured number of attempts; exhausted
         * messages are rejected and routed to the dead-letter queue.
         */
        @Bean
        public SimpleRabbitListenerContainerFactory analysisListenerContainerFactory(
                        ConnectionFactory connectionFactory, AnalysisProperties properties) {
                SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
                factory.setConnectionFactory(connectionFactory);
                factory.setConcurrentConsumers(2);
                factory.setMaxConcurrentConsumers(4);
                factory.setDefaultRequeueRejected(false);
                factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                                .maxRetries(properties.maxAttempts())
                                .backOffOptions(2000, 2.0, 15000)
                                .recoverer(new RejectAndDontRequeueRecoverer())
                                .build());
                return factory;
        }
}
