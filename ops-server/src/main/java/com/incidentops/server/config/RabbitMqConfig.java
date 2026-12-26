package com.incidentops.server.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.incidentops.server.incident.IncidentIngestMessage;
import com.incidentops.server.incident.IncidentStatusUpdater;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;

/**
 * RabbitMQ topology and worker retry/DLQ configuration for asynchronous incident processing.
 */
@Configuration
public class RabbitMqConfig {

    private static final Logger log = LoggerFactory.getLogger(RabbitMqConfig.class);

    public static final String INCIDENTS_EXCHANGE = "incidents.exchange";
    public static final String INGEST_QUEUE = "incidents.ingest";
    public static final String INGEST_ROUTING_KEY = "incidents.ingest";

    public static final String DLQ_EXCHANGE = "incidents.dlq.exchange";
    public static final String DLQ_QUEUE = "incidents.dlq";
    public static final String DLQ_ROUTING_KEY = "incidents.dlq";

    /**
     * Declares the durable direct exchange receiving new incident ingestion messages.
     */
    @Bean
    public DirectExchange incidentsExchange() {
        return new DirectExchange(INCIDENTS_EXCHANGE, true, false);
    }

    /**
     * Declares the durable dead-letter exchange receiving exhausted incident messages.
     */
    @Bean
    public DirectExchange incidentsDlqExchange() {
        return new DirectExchange(DLQ_EXCHANGE, true, false);
    }

    /**
     * Declares the durable work queue wired to route rejected messages to {@code incidents.dlq}.
     */
    @Bean
    public Queue incidentsIngestQueue() {
        return QueueBuilder.durable(INGEST_QUEUE)
                .deadLetterExchange(DLQ_EXCHANGE)
                .deadLetterRoutingKey(DLQ_ROUTING_KEY)
                .build();
    }

    /**
     * Declares the durable Dead Letter Queue holding failed incident messages for inspection.
     */
    @Bean
    public Queue incidentsDlq() {
        return QueueBuilder.durable(DLQ_QUEUE).build();
    }

    /**
     * Binds {@code incidents.ingest} to {@code incidents.exchange}.
     */
    @Bean
    public Binding incidentsIngestBinding(Queue incidentsIngestQueue, DirectExchange incidentsExchange) {
        return BindingBuilder.bind(incidentsIngestQueue).to(incidentsExchange).with(INGEST_ROUTING_KEY);
    }

    /**
     * Binds {@code incidents.dlq} to {@code incidents.dlq.exchange}.
     */
    @Bean
    public Binding incidentsDlqBinding(Queue incidentsDlq, DirectExchange incidentsDlqExchange) {
        return BindingBuilder.bind(incidentsDlq).to(incidentsDlqExchange).with(DLQ_ROUTING_KEY);
    }

    /**
     * Serializes AMQP payloads as JSON using the Spring Boot {@link ObjectMapper}.
     */
    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    /**
     * Configures 3-attempt exponential backoff and marks DB records {@code FAILED} before DLQ routing.
     */
    @Bean
    public RetryOperationsInterceptor incidentRetryInterceptor(
            ObjectMapper objectMapper,
            IncidentStatusUpdater statusUpdater
    ) {
        MessageRecoverer recoverer = (message, cause) -> {
            try {
                IncidentIngestMessage payload = objectMapper.readValue(
                        message.getBody(),
                        IncidentIngestMessage.class
                );
                if (payload.incidentId() != null) {
                    statusUpdater.markFailed(payload.incidentId());
                    log.warn("Marked incident {} as FAILED and routing message to DLQ: {}",
                            payload.incidentId(), cause.getMessage());
                }
            } catch (Exception ex) {
                log.error("Failed to mark incident FAILED during DLQ recovery", ex);
            }
            throw new AmqpRejectAndDontRequeueException("Retries exhausted; routing to DLQ", cause);
        };

        return RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(200L, 2.0, 1000L)
                .recoverer(recoverer)
                .build();
    }

    /**
     * Configures listener container with {@code prefetch=1} so slow LLM calls do not starve workers.
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory,
            MessageConverter jacksonMessageConverter,
            RetryOperationsInterceptor incidentRetryInterceptor
    ) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jacksonMessageConverter);
        factory.setPrefetchCount(1);
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(incidentRetryInterceptor);
        return factory;
    }
}
