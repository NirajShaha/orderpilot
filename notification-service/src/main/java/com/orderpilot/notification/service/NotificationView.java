package com.orderpilot.notification.service;

import com.orderpilot.notification.domain.Notification;
import com.orderpilot.notification.domain.NotificationStatus;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(
        UUID id,
        UUID orderId,
        UUID userId,
        String eventType,
        String recipient,
        String subject,
        String body,
        NotificationStatus status,
        int attempts,
        String lastError,
        Instant createdAt,
        Instant updatedAt
) {
    public static NotificationView from(Notification notification) {
        return new NotificationView(
                notification.getId(),
                notification.getOrderId(),
                notification.getUserId(),
                notification.getEventType(),
                notification.getRecipient(),
                notification.getSubject(),
                notification.getBody(),
                notification.getStatus(),
                notification.getAttempts(),
                notification.getLastError(),
                notification.getCreatedAt(),
                notification.getUpdatedAt()
        );
    }
}