package com.orderpilot.inventory.event;

import com.orderpilot.inventory.stock.ReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Component
public class OrderEventListener {

    private static final Logger log = LoggerFactory.getLogger(OrderEventListener.class);

    private final ObjectMapper objectMapper;
    private final ReservationService reservationService;
    private final InventoryEventPublisher eventPublisher;

    public OrderEventListener(ObjectMapper objectMapper,
                              ReservationService reservationService,
                              InventoryEventPublisher eventPublisher) {
        this.objectMapper = objectMapper;
        this.reservationService = reservationService;
        this.eventPublisher = eventPublisher;
    }

    @KafkaListener(topics = "order-events", groupId = "${spring.kafka.consumer.group-id}")
    public void onOrderEvent(String payload) {
        OrderEvent event;
        try {
            event = objectMapper.readValue(payload, OrderEvent.class);
        } catch (Exception ex) {
            log.error("Ignoring unreadable order event: {}", ex.getMessage());
            return;
        }

        if (!"order.created".equals(event.eventType())) {
            log.debug("Ignoring order event type {}", event.eventType());
            return;
        }

        handleOrderCreated(event);
    }

    private void handleOrderCreated(OrderEvent event) {
        try {
            for (OrderEvent.Item item : event.items()) {
                reservationService.reserve(event.orderId(), item.productId(), item.quantity());
            }
            eventPublisher.publishReserved(event);
            log.info("Reserved stock for order {} ({} items)", event.orderId(), event.items().size());
        } catch (Exception ex) {
            String reason = (ex instanceof ResponseStatusException rse && rse.getReason() != null)
                    ? rse.getReason()
                    : ex.getMessage();
            log.warn("Failed to reserve stock for order {}: {}", event.orderId(), reason);

            for (OrderEvent.Item item : event.items()) {
                try {
                    reservationService.releaseIfPresent(event.orderId(), item.productId());
                } catch (Exception cleanupEx) {
                    log.warn("Compensation failed for order {} product {}: {}",
                            event.orderId(), item.productId(), cleanupEx.getMessage());
                }
            }

            eventPublisher.publishFailed(event, reason);
        }
    }
}