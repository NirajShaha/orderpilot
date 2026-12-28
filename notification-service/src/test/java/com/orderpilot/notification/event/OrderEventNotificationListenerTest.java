package com.orderpilot.notification.event;

import com.orderpilot.notification.domain.Notification;
import com.orderpilot.notification.service.NotificationService;
import com.orderpilot.notification.service.NotificationView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OrderEventNotificationListenerTest {

    private NotificationService notificationService;
    private NotificationEventPublisher eventPublisher;
    private OrderEventNotificationListener listener;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        eventPublisher = mock(NotificationEventPublisher.class);
        listener = new OrderEventNotificationListener(new ObjectMapper(), notificationService, eventPublisher);
    }

    @Test
    void ignoresUnreadablePayload() {
        listener.onOrderEvent("not valid json");

        verifyNoInteractions(notificationService, eventPublisher);
    }

    @Test
    void ignoresOrderEventsThatAreNotConfirmedOrCancelled() {
        UUID orderId = UUID.randomUUID();
        String payload = """
                {"eventId":"%s","eventType":"order.created","orderId":"%s","userId":"%s","totalAmount":100.00,"currency":"INR","items":[]}
                """.formatted(UUID.randomUUID(), orderId, UUID.randomUUID());

        listener.onOrderEvent(payload);

        verifyNoInteractions(notificationService, eventPublisher);
    }

    @Test
    void createsNotificationAndQueuesSendForConfirmedOrder() {
        UUID orderId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String payload = """
                {"eventId":"%s","eventType":"order.confirmed","orderId":"%s","userId":"%s","totalAmount":2998.00,"currency":"INR","items":[]}
                """.formatted(UUID.randomUUID(), orderId, userId);
        NotificationView view = view();
        when(notificationService.createFromOrderEvent(any(OrderEvent.class))).thenReturn(view);

        listener.onOrderEvent(payload);

        ArgumentCaptor<OrderEvent> captor = ArgumentCaptor.forClass(OrderEvent.class);
        verify(notificationService).createFromOrderEvent(captor.capture());
        assertEquals("order.confirmed", captor.getValue().eventType());
        assertEquals(orderId, captor.getValue().orderId());
        assertEquals(userId, captor.getValue().userId());
        verify(eventPublisher).publishSend(view.id());
    }

    @Test
    void createsNotificationAndQueuesSendForCancelledOrder() {
        UUID orderId = UUID.randomUUID();
        String payload = """
                {"eventId":"%s","eventType":"order.cancelled","orderId":"%s","userId":"%s","totalAmount":1499.00,"currency":"INR","items":[]}
                """.formatted(UUID.randomUUID(), orderId, UUID.randomUUID());
        NotificationView view = view();
        when(notificationService.createFromOrderEvent(any(OrderEvent.class))).thenReturn(view);

        listener.onOrderEvent(payload);

        verify(eventPublisher).publishSend(view.id());
    }

    @Test
    void doesNotPublishWhenNotificationAlreadyExists() {
        String payload = """
                {"eventId":"%s","eventType":"order.confirmed","orderId":"%s","userId":"%s","totalAmount":100.00,"currency":"INR","items":[]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        when(notificationService.createFromOrderEvent(any(OrderEvent.class))).thenReturn(null);

        listener.onOrderEvent(payload);

        verifyNoInteractions(eventPublisher);
    }

    private NotificationView view() {
        Notification notification = new Notification(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "order.confirmed",
                "user-test@orderpilot.local",
                "Subject",
                "Body"
        );
        return NotificationView.from(notification);
    }
}
