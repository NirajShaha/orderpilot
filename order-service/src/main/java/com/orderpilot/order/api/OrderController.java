package com.orderpilot.order.api;

import com.orderpilot.order.invoice.InvoiceService;
import com.orderpilot.order.invoice.InvoiceUrlResponse;
import com.orderpilot.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;
    private final InvoiceService invoiceService;

    public OrderController(OrderService orderService, InvoiceService invoiceService) {
        this.orderService = orderService;
        this.invoiceService = invoiceService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody CreateOrderRequest request) {
        return orderService.create(UUID.fromString(jwt.getSubject()), request);
    }

    @GetMapping
    public List<OrderResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return orderService.listForUser(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public List<OrderResponse> listAll() {
        return orderService.listAll();
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        boolean admin = "ADMIN".equals(jwt.getClaimAsString("role"));
        return orderService.getForUser(id, UUID.fromString(jwt.getSubject()), admin);
    }

    @GetMapping("/{id}/invoice-url")
    public InvoiceUrlResponse invoiceUrl(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        boolean admin = "ADMIN".equals(jwt.getClaimAsString("role"));
        return invoiceService.getOrCreateInvoiceUrl(id, UUID.fromString(jwt.getSubject()), admin);
    }
}