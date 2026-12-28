package com.orderpilot.payment.event;

import com.orderpilot.payment.api.PaymentResponse;
import com.orderpilot.payment.config.PaymentKafkaConfig;
import com.orderpilot.payment.domain.PaymentStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class PaymentEventPublisher {

    private static final int SEND_TIMEOUT_SECONDS = 5;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public PaymentEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(PaymentResponse payment) {
        String eventType = payment.status() == PaymentStatus.SUCCEEDED ? "payment.succeeded" : "payment.failed";
        PaymentEventPayload payload = new PaymentEventPayload(
                UUID.randomUUID(),
                eventType,
                payment.orderId(),
                payment.amount(),
                payment.currency(),
                payment.providerReference(),
                payment.failureReason(),
                Instant.now()
        );

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize " + eventType + " event", ex);
        }

        try {
            kafkaTemplate.send(PaymentKafkaConfig.PAYMENT_EVENTS_TOPIC, payment.orderId().toString(), json)
                    .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to publish " + eventType + " for order " + payment.orderId(), ex);
        }
    }
}