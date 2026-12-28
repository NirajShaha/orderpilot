package com.orderpilot.notification.repository;

import com.orderpilot.notification.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByOrderIdAndEventType(UUID orderId, String eventType);
}