package com.orderpilot.order.messaging;

import com.orderpilot.order.config.OrderExpiryRabbitConfig;
import com.orderpilot.order.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class OrderExpiryListener {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryListener.class);

    private final OrderService orderService;

    public OrderExpiryListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = OrderExpiryRabbitConfig.PROCESS_QUEUE)
    public void onExpiryMessage(String orderId) {
        try {
            orderService.expireOrder(UUID.fromString(orderId));
        } catch (Exception ex) {
            log.warn("Failed to process expiry for order {}: {}", orderId, ex.getMessage());
        }
    }
}