package com.orderpilot.notification.service;

import com.orderpilot.notification.domain.Notification;
import com.orderpilot.notification.domain.NotificationStatus;
import com.orderpilot.notification.event.OrderEvent;
import com.orderpilot.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public NotificationView createFromOrderEvent(OrderEvent event) {
        boolean confirmed = "order.confirmed".equals(event.eventType());
        boolean cancelled = "order.cancelled".equals(event.eventType());
        if (!confirmed && !cancelled) {
            return null;
        }

        if (notificationRepository.existsByOrderIdAndEventType(event.orderId(), event.eventType())) {
            return null;
        }

        String recipient = "user-" + (event.userId() != null ? event.userId() : "unknown") + "@orderpilot.local";
        String shortId = event.orderId().toString().substring(0, 8);
        String subject = "Order " + shortId + (confirmed ? " confirmed" : " cancelled");
        String body = "Hello, your order " + event.orderId() + " for " + event.totalAmount() + " " + event.currency()
                + " has been " + (confirmed ? "confirmed." : "cancelled.");

        Notification notification = new Notification(
                event.orderId(),
                event.userId(),
                event.eventType(),
                recipient,
                subject,
                body
        );
        return NotificationView.from(notificationRepository.saveAndFlush(notification));
    }

    @Transactional
    public NotificationView startAttempt(UUID notificationId) {
        Optional<Notification> existing = notificationRepository.findById(notificationId);
        if (existing.isEmpty()) {
            return null;
        }
        Notification notification = existing.get();
        if (notification.getStatus() == NotificationStatus.SENT || notification.getStatus() == NotificationStatus.DLQ) {
            return null;
        }
        notification.incrementAttempts();
        notificationRepository.saveAndFlush(notification);
        return NotificationView.from(notification);
    }

    @Transactional
    public void markSent(UUID notificationId) {
        notificationRepository.findById(notificationId).ifPresent(notification -> {
            notification.markSent();
            notificationRepository.save(notification);
        });
    }

    @Transactional
    public boolean recordFailure(UUID notificationId, String error, int maxAttempts) {
        Notification notification = notificationRepository.findById(notificationId).orElseThrow();
        if (notification.getAttempts() >= maxAttempts) {
            notification.markDlq(error);
            notificationRepository.save(notification);
            return false;
        }
        notification.markRetrying(error);
        notificationRepository.save(notification);
        return true;
    }
}