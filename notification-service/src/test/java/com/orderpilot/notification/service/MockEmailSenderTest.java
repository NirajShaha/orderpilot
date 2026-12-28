package com.orderpilot.notification.service;

import com.orderpilot.notification.domain.Notification;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockEmailSenderTest {

    @Test
    void sendsWithoutThrowingByDefault() {
        MockEmailSender sender = new MockEmailSender("");

        assertDoesNotThrow(() -> sender.send(view("order.confirmed")));
        assertDoesNotThrow(() -> sender.send(view("order.cancelled")));
    }

    @Test
    void handlesNullFailureConfiguration() {
        MockEmailSender sender = new MockEmailSender(null);

        assertDoesNotThrow(() -> sender.send(view("order.confirmed")));
    }

    @Test
    void throwsForConfiguredFailureEventTypeOnly() {
        MockEmailSender sender = new MockEmailSender("  order.cancelled  ");

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> sender.send(view("order.cancelled")));
        assertTrue(ex.getMessage().contains("order.cancelled"));
        assertDoesNotThrow(() -> sender.send(view("order.confirmed")));
    }

    private NotificationView view(String eventType) {
        Notification notification = new Notification(
                UUID.randomUUID(),
                UUID.randomUUID(),
                eventType,
                "user-test@orderpilot.local",
                "Subject",
                "Body"
        );
        notification.incrementAttempts();
        return NotificationView.from(notification);
    }
}
