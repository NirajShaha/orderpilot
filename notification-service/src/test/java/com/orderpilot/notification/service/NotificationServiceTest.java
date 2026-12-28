package com.orderpilot.notification.service;

import com.orderpilot.notification.domain.Notification;
import com.orderpilot.notification.domain.NotificationStatus;
import com.orderpilot.notification.event.OrderEvent;
import com.orderpilot.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NotificationServiceTest {

    private NotificationRepository notificationRepository;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        notificationService = new NotificationService(notificationRepository);
        when(notificationRepository.saveAndFlush(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void ignoresEventsThatAreNotOrderLifecycleEvents() {
        UUID orderId = UUID.randomUUID();
        OrderEvent event = event("order.created", orderId, UUID.randomUUID());

        NotificationView result = notificationService.createFromOrderEvent(event);

        assertNull(result);
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void createsPendingNotificationForConfirmedOrder() {
        UUID orderId = UUID.fromString("12345678-1111-2222-3333-444444444444");
        UUID userId = UUID.randomUUID();
        when(notificationRepository.existsByOrderIdAndEventType(orderId, "order.confirmed")).thenReturn(false);

        NotificationView result = notificationService.createFromOrderEvent(event("order.confirmed", orderId, userId));

        assertNotNull(result);
        assertEquals(orderId, result.orderId());
        assertEquals(userId, result.userId());
        assertEquals("order.confirmed", result.eventType());
        assertEquals("user-" + userId + "@orderpilot.local", result.recipient());
        assertEquals("Order 12345678 confirmed", result.subject());
        assertTrue(result.body().contains(orderId.toString()));
        assertTrue(result.body().contains("2998.00 INR"));
        assertTrue(result.body().contains("confirmed."));
        assertEquals(NotificationStatus.PENDING, result.status());
        assertEquals(0, result.attempts());
        verify(notificationRepository).saveAndFlush(any(Notification.class));
    }

    @Test
    void createsCancelledNotificationAndHandlesMissingUserId() {
        UUID orderId = UUID.randomUUID();
        when(notificationRepository.existsByOrderIdAndEventType(orderId, "order.cancelled")).thenReturn(false);

        NotificationView result = notificationService.createFromOrderEvent(event("order.cancelled", orderId, null));

        assertNotNull(result);
        assertNull(result.userId());
        assertEquals("user-unknown@orderpilot.local", result.recipient());
        assertEquals("Order " + orderId.toString().substring(0, 8) + " cancelled", result.subject());
        assertTrue(result.body().contains("cancelled."));
        assertEquals(NotificationStatus.PENDING, result.status());
    }

    @Test
    void skipsDuplicateNotificationForSameOrderAndEventType() {
        UUID orderId = UUID.randomUUID();
        when(notificationRepository.existsByOrderIdAndEventType(orderId, "order.confirmed")).thenReturn(true);

        NotificationView result = notificationService.createFromOrderEvent(
                event("order.confirmed", orderId, UUID.randomUUID()));

        assertNull(result);
        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void startAttemptIncrementsAttemptsForPendingNotification() {
        Notification notification = notification();
        when(notificationRepository.findById(notification.getId())).thenReturn(Optional.of(notification));

        NotificationView view = notificationService.startAttempt(notification.getId());

        assertNotNull(view);
        assertEquals(1, view.attempts());
        assertEquals(NotificationStatus.PENDING, view.status());
        verify(notificationRepository).saveAndFlush(notification);
    }

    @Test
    void startAttemptReturnsNullForMissingSentOrDlqNotification() {
        UUID missingId = UUID.randomUUID();
        when(notificationRepository.findById(missingId)).thenReturn(Optional.empty());
        assertNull(notificationService.startAttempt(missingId));

        Notification sent = notification();
        sent.markSent();
        when(notificationRepository.findById(sent.getId())).thenReturn(Optional.of(sent));
        assertNull(notificationService.startAttempt(sent.getId()));

        Notification dlq = notification();
        dlq.markDlq("failed");
        when(notificationRepository.findById(dlq.getId())).thenReturn(Optional.of(dlq));
        assertNull(notificationService.startAttempt(dlq.getId()));

        verify(notificationRepository, never()).saveAndFlush(any(Notification.class));
    }

    @Test
    void startAttemptAllowsRetryingNotification() {
        Notification retrying = notification();
        retrying.markRetrying("temporary error");
        when(notificationRepository.findById(retrying.getId())).thenReturn(Optional.of(retrying));

        NotificationView view = notificationService.startAttempt(retrying.getId());

        assertNotNull(view);
        assertEquals(1, view.attempts());
        assertEquals(NotificationStatus.RETRYING, view.status());
    }

    @Test
    void markSentUpdatesStatusAndIgnoresMissingNotification() {
        Notification notification = notification();
        notification.markRetrying("old error");
        when(notificationRepository.findById(notification.getId())).thenReturn(Optional.of(notification));

        notificationService.markSent(notification.getId());

        assertEquals(NotificationStatus.SENT, notification.getStatus());
        assertNull(notification.getLastError());
        verify(notificationRepository).save(notification);

        UUID missingId = UUID.randomUUID();
        when(notificationRepository.findById(missingId)).thenReturn(Optional.empty());
        notificationService.markSent(missingId);
    }

    @Test
    void recordFailureMarksRetryingUntilMaxAttemptsIsReached() {
        Notification notification = notification();
        notification.incrementAttempts();
        when(notificationRepository.findById(notification.getId())).thenReturn(Optional.of(notification));

        boolean willRetry = notificationService.recordFailure(notification.getId(), "smtp down", 3);

        assertTrue(willRetry);
        assertEquals(NotificationStatus.RETRYING, notification.getStatus());
        assertEquals("smtp down", notification.getLastError());
        verify(notificationRepository).save(notification);
    }

    @Test
    void recordFailureMovesNotificationToDlqWhenAttemptsAreExhausted() {
        Notification notification = notification();
        notification.incrementAttempts();
        notification.incrementAttempts();
        notification.incrementAttempts();
        when(notificationRepository.findById(notification.getId())).thenReturn(Optional.of(notification));

        boolean willRetry = notificationService.recordFailure(notification.getId(), "smtp down", 3);

        assertFalse(willRetry);
        assertEquals(NotificationStatus.DLQ, notification.getStatus());
        assertEquals(3, notification.getAttempts());
        assertEquals("smtp down", notification.getLastError());
        verify(notificationRepository).save(notification);
    }

    @Test
    void recordFailureTruncatesVeryLongErrors() {
        Notification notification = notification();
        notification.incrementAttempts();
        when(notificationRepository.findById(notification.getId())).thenReturn(Optional.of(notification));
        String longError = "x".repeat(700);

        notificationService.recordFailure(notification.getId(), longError, 3);

        assertEquals(500, notification.getLastError().length());
        assertEquals(NotificationStatus.RETRYING, notification.getStatus());
    }

    private OrderEvent event(String eventType, UUID orderId, UUID userId) {
        return new OrderEvent(
                UUID.randomUUID(),
                eventType,
                orderId,
                userId,
                new BigDecimal("2998.00"),
                "INR",
                List.of(),
                null
        );
    }

    private Notification notification() {
        return new Notification(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "order.confirmed",
                "user-test@orderpilot.local",
                "Order confirmed",
                "Your order was confirmed."
        );
    }
}
