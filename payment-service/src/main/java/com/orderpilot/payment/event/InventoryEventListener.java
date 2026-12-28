package com.orderpilot.payment.event;

import com.orderpilot.payment.api.PaymentResponse;
import com.orderpilot.payment.api.ProcessPaymentRequest;
import com.orderpilot.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class InventoryEventListener {

    private static final Logger log = LoggerFactory.getLogger(InventoryEventListener.class);

    private final ObjectMapper objectMapper;
    private final PaymentService paymentService;
    private final PaymentEventPublisher eventPublisher;

    public InventoryEventListener(ObjectMapper objectMapper,
                                  PaymentService paymentService,
                                  PaymentEventPublisher eventPublisher) {
        this.objectMapper = objectMapper;
        this.paymentService = paymentService;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(topics = "inventory-events", groupId = "${spring.kafka.consumer.group-id}")
    public void onInventoryEvent(String payload) {
        InventoryEvent event;
        try {
            event = objectMapper.readValue(payload, InventoryEvent.class);
        } catch (Exception ex) {
            log.error("Ignoring unreadable inventory event: {}", ex.getMessage());
            return;
        }

        if (!"inventory.reserved".equals(event.eventType())) {
            log.debug("Ignoring inventory event type {}", event.eventType());
            return;
        }

        PaymentResponse payment = paymentService.process(new ProcessPaymentRequest(
                event.orderId(),
                event.totalAmount(),
                event.currency()
        ));
        eventPublisher.publish(payment);
        log.info("Processed payment for order {} status={} ref={}",
                payment.orderId(), payment.status(), payment.providerReference());
    }
}