package com.orderpilot.notification.event;

import com.orderpilot.notification.config.NotificationRabbitConfig;
import com.orderpilot.notification.service.MockEmailSender;
import com.orderpilot.notification.service.NotificationService;
import com.orderpilot.notification.service.NotificationView;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class NotificationSendListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationSendListener.class);

    private final NotificationService notificationService;
    private final MockEmailSender emailSender;
    private final NotificationEventPublisher eventPublisher;
    private final int maxAttempts;

    public NotificationSendListener(NotificationService notificationService,
                                    MockEmailSender emailSender,
                                    NotificationEventPublisher eventPublisher,
                                    @Value("${app.notification.max-attempts}") int maxAttempts) {
        this.notificationService = notificationService;
        this.emailSender = emailSender;
        this.eventPublisher = eventPublisher;
        this.maxAttempts = maxAttempts;
    }

    @RabbitListener(queues = NotificationRabbitConfig.SEND_QUEUE)
    public void onSendMessage(String notificationId) {
        UUID id;
        try {
            id = UUID.fromString(notificationId);
        } catch (Exception ex) {
            log.error("Ignoring invalid notification id payload: {}", notificationId);
            return;
        }

        NotificationView notification = notificationService.startAttempt(id);
        if (notification == null) {
            log.info("Skipping notification {} (missing or already SENT/DLQ)", id);
            return;
        }

        try {
            emailSender.send(notification);
            notificationService.markSent(id);
            log.info("Notification {} sent on attempt {}", id, notification.attempts());
        } catch (Exception ex) {
            boolean willRetry = notificationService.recordFailure(id, ex.getMessage(), maxAttempts);
            if (willRetry) {
                eventPublisher.publishRetry(id);
                log.warn("Notification {} attempt {}/{} failed ({}); scheduled retry",
                        id, notification.attempts(), maxAttempts, ex.getMessage());
            } else {
                log.error("Notification {} failed after {} attempts ({}); moving to DLQ",
                        id, notification.attempts(), ex.getMessage());
                throw new AmqpRejectAndDontRequeueException("Notification moved to DLQ", ex);
            }
        }
    }
}