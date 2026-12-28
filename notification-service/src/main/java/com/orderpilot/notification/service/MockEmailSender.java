package com.orderpilot.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MockEmailSender {

    private static final Logger log = LoggerFactory.getLogger(MockEmailSender.class);

    private final String failEventType;

    public MockEmailSender(@Value("${app.notification.fail-event-type:}") String failEventType) {
        this.failEventType = failEventType == null ? "" : failEventType.trim();
    }

    public void send(NotificationView notification) {
        if (!failEventType.isEmpty() && failEventType.equals(notification.eventType())) {
            throw new IllegalStateException("Simulated email provider failure for " + notification.eventType());
        }
        log.info("EMAIL SENT to {} | order={} | event={} | attempt={}",
                notification.recipient(), notification.orderId(), notification.eventType(), notification.attempts());
    }
}