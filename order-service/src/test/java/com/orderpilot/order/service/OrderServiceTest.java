package com.orderpilot.order.service;

import com.orderpilot.order.api.CreateOrderRequest;
import com.orderpilot.order.api.OrderItemRequest;
import com.orderpilot.order.api.OrderResponse;
import com.orderpilot.order.client.CatalogClient;
import com.orderpilot.order.domain.Order;
import com.orderpilot.order.domain.OrderStatus;
import com.orderpilot.order.messaging.OrderExpiryPublisher;
import com.orderpilot.order.outbox.OutboxService;
import com.orderpilot.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    private OrderRepository orderRepository;
    private CatalogClient catalogClient;
    private OutboxService outboxService;
    private OrderExpiryPublisher expiryPublisher;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        catalogClient = mock(CatalogClient.class);
        outboxService = mock(OutboxService.class);
        expiryPublisher = mock(OrderExpiryPublisher.class);
        orderService = new OrderService(orderRepository, catalogClient, outboxService, expiryPublisher);
    }

    @Test
    void createComputesTotalFromCatalogPricesAndEnqueuesOutbox() {
        UUID userId = UUID.randomUUID();
        when(catalogClient.getProduct(1L)).thenReturn(new CatalogClient.CatalogProduct(
                1L, "Mouse", "desc", new BigDecimal("1499.00"), "INR", null, true, null, null));
        when(orderRepository.saveAndFlush(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        OrderResponse response = orderService.create(userId, new CreateOrderRequest(List.of(new OrderItemRequest(1L, 2))));

        assertEquals(OrderStatus.PENDING, response.status());
        assertEquals(0, new BigDecimal("2998.00").compareTo(response.totalAmount()));
        assertEquals("INR", response.currency());
        assertEquals(1, response.items().size());
        assertEquals(0, new BigDecimal("2998.00").compareTo(response.items().get(0).lineTotal()));
        verify(outboxService).enqueueOrderEvent(eq("order.created"), any(Order.class));
        verify(expiryPublisher).scheduleExpiry(response.id());
    }

    @Test
    void createRejectsDuplicateProductWithoutCallingCatalogOrOutbox() {
        UUID userId = UUID.randomUUID();
        CreateOrderRequest request = new CreateOrderRequest(List.of(
                new OrderItemRequest(1L, 1),
                new OrderItemRequest(1L, 2)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> orderService.create(userId, request));

        assertEquals(400, ex.getStatusCode().value());
        verifyNoInteractions(catalogClient, outboxService, expiryPublisher);
    }

    @Test
    void listAllReturnsRecentOrdersForAdmins() {
        Order order = existingOrder();
        when(orderRepository.findTop100ByOrderByCreatedAtDesc()).thenReturn(List.of(order));

        List<OrderResponse> orders = orderService.listAll();

        assertEquals(1, orders.size());
        assertEquals(order.getId(), orders.get(0).id());
        assertEquals(OrderStatus.PENDING, orders.get(0).status());
    }

    @Test
    void inventoryReservedMovesPendingOrderToInventoryReserved() {
        Order order = existingOrder();
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.onInventoryReserved(order.getId());

        assertEquals(OrderStatus.INVENTORY_RESERVED, order.getStatus());
        verify(orderRepository).save(order);
        verifyNoInteractions(outboxService);
    }

    @Test
    void inventoryFailedCancelsOrderAndEnqueuesCancelledEvent() {
        Order order = existingOrder();
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.onInventoryFailed(order.getId());

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outboxService).enqueueOrderEvent("order.cancelled", order);
    }

    @Test
    void paymentSucceededConfirmsOrderAndEnqueuesConfirmedEvent() {
        Order order = existingOrder();
        order.changeStatus(OrderStatus.INVENTORY_RESERVED);
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.onPaymentSucceeded(order.getId());

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verify(outboxService).enqueueOrderEvent("order.confirmed", order);
    }

    @Test
    void duplicatePaymentSucceededIsIgnored() {
        Order order = existingOrder();
        order.changeStatus(OrderStatus.CONFIRMED);
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.onPaymentSucceeded(order.getId());

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verifyNoInteractions(outboxService);
        verify(orderRepository, never()).save(order);
    }

    @Test
    void paymentFailedCancelsOrderAndDuplicateIsIgnored() {
        Order order = existingOrder();
        order.changeStatus(OrderStatus.INVENTORY_RESERVED);
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.onPaymentFailed(order.getId());
        orderService.onPaymentFailed(order.getId());

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outboxService).enqueueOrderEvent("order.cancelled", order);
    }

    @Test
    void expireOrderCancelsPendingOrder() {
        Order order = existingOrder();
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.expireOrder(order.getId());

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(outboxService).enqueueOrderEvent("order.cancelled", order);
    }

    @Test
    void expireOrderIgnoresConfirmedOrder() {
        Order order = existingOrder();
        order.changeStatus(OrderStatus.CONFIRMED);
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));

        orderService.expireOrder(order.getId());

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verifyNoInteractions(outboxService);
        verify(orderRepository, never()).save(order);
    }

    private Order existingOrder() {
        Order order = new Order(UUID.randomUUID(), "INR");
        when(orderRepository.findByIdForUpdate(order.getId())).thenReturn(Optional.of(order));
        return order;
    }
}