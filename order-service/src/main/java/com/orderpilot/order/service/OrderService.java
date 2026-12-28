package com.orderpilot.order.service;

import com.orderpilot.order.api.CreateOrderRequest;
import com.orderpilot.order.api.OrderItemRequest;
import com.orderpilot.order.api.OrderResponse;
import com.orderpilot.order.client.CatalogClient;
import com.orderpilot.order.domain.Order;
import com.orderpilot.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.orderpilot.order.outbox.OutboxService;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CatalogClient catalogClient;
    private final OutboxService outboxService;

    public OrderService(OrderRepository orderRepository, CatalogClient catalogClient, OutboxService outboxService) {
        this.orderRepository = orderRepository;
        this.catalogClient = catalogClient;
        this.outboxService = outboxService;
    }

    @Transactional
    public OrderResponse create(UUID userId, CreateOrderRequest request) {
        Set<Long> seen = new HashSet<>();
        for (OrderItemRequest item : request.items()) {
            if (!seen.add(item.productId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Duplicate product in order: " + item.productId());
            }
        }

        List<CatalogClient.CatalogProduct> products = new ArrayList<>();
        String currency = null;
        for (OrderItemRequest item : request.items()) {
            CatalogClient.CatalogProduct product = catalogClient.getProduct(item.productId());
            if (!product.active()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product is not available: " + item.productId());
            }
            if (currency == null) {
                currency = product.currency();
            } else if (!currency.equals(product.currency())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All order items must use the same currency");
            }
            products.add(product);
        }

        Order order = new Order(userId, currency);
        for (int i = 0; i < request.items().size(); i++) {
            OrderItemRequest item = request.items().get(i);
            CatalogClient.CatalogProduct product = products.get(i);
            order.addItem(product.id(), product.name(), product.price(), item.quantity());
        }

        Order saved = orderRepository.saveAndFlush(order);
        outboxService.enqueueOrderEvent("order.created", saved);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listForUser(UUID userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getForUser(UUID orderId, UUID userId, boolean admin) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!admin && !order.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        return OrderResponse.from(order);
    }
}