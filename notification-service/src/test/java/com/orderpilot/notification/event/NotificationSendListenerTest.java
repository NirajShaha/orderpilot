package com.orderpilot.notification.event;

import com.orderpilot.notification.domain.Notification;
import com.orderpilot.notification.service.MockEmailSender;
import com.orderpilot.notification.service.NotificationService;
import com.orderpilot.notification.service.NotificationView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NotificationSendListenerTest {

    private NotificationService notificationService;
    private MockEmailSender emailSender;
    private NotificationEventPublisher eventPublisher;
    private NotificationSendListener listener;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        emailSender = mock(MockEmailSender.class);
        eventPublisher = mock(NotificationEventPublisher.class);
        listener = new NotificationSendListener(notificationService, emailSender, eventPublisher, 3);
    }

    @Test
    void ignoresPayloadThatIsNotAValidUuid() {
        listener.onSendMessage("not-a-uuid");

        verifyNoInteractions(notificationService, emailSender, eventPublisher);
    }

    @Test
    void skipsNotificationThatIsMissingOrAlreadyFinal() {
        UUID id = UUID.randomUUID();
        when(notificationService.startAttempt(id)).thenReturn(null);

        listener.onSendMessage(id.toString());

        verifyNoInteractions(emailSender, eventPublisher);
        verify(notificationService, never()).markSent(any());
        verify(notificationService, never()).recordFailure(any(), anyString(), anyInt());
    }

    @Test
    void sendsEmailAndMarksNotificationSent() {
        UUID id = UUID.randomUUID();
        NotificationView view = view(id, 1);
        when(notificationService.startAttempt(id)).thenReturn(view);

        listener.onSendMessage(id.toString());

        verify(emailSender).send(view);
        verify(notificationService).markSent(id);
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void schedulesRetryWhenSendFailsAndAttemptsRemain() {
        UUID id = UUID.randomUUID();
        NotificationView view = view(id, 1);
        when(notificationService.startAttempt(id)).thenReturn(view);
        doThrow(new IllegalStateException("smtp down")).when(emailSender).send(view);
        when(notificationService.recordFailure(id, "smtp down", 3)).thenReturn(true);

        assertDoesNotThrow(() -> listener.onSendMessage(id.toString()));

        verify(notificationService).recordFailure(id, "smtp down", 3);
        verify(eventPublisher).publishRetry(id);
        verify(notificationService, never()).markSent(id);
    }

    @Test
    void rejectsMessageWhenAttemptsAreExhausted() {
        UUID id = UUID.randomUUID();
        NotificationView view = view(id, 3);
        when(notificationService.startAttempt(id)).thenReturn(view);
        doThrow(new IllegalStateException("smtp down")).when(emailSender).send(view);
        when(notificationService.recordFailure(id, "smtp down", 3)).thenReturn(false);

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onSendMessage(id.toString()));

        verify(notificationService).recordFailure(id, "smtp down", 3);
        verify(eventPublisher, never()).publishRetry(any());
        verify(notificationService, never()).markSent(id);
    }

    private NotificationView view(UUID id, int attempts) {
        Notification notification = new Notification(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "order.confirmed",
                "user-test@orderpilot.local",
                "Subject",
                "Body"
        );
        for (int i = 0; i < attempts; i++) {
            notification.incrementAttempts();
        }
        return new NotificationView(
                id,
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
