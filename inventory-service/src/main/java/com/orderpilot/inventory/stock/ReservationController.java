package com.orderpilot.inventory.stock;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/stock/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationResponse reserve(@Valid @RequestBody ReserveStockRequest request) {
        return reservationService.reserve(request.orderId(), request.productId(), request.quantity());
    }

    @PostMapping("/{orderId}/{productId}/release")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationResponse release(@PathVariable UUID orderId, @PathVariable Long productId) {
        return reservationService.release(orderId, productId);
    }

    @PostMapping("/{orderId}/{productId}/commit")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationResponse commit(@PathVariable UUID orderId, @PathVariable Long productId) {
        return reservationService.commit(orderId, productId);
    }
}