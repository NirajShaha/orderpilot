package com.orderpilot.payment.service;

import com.orderpilot.payment.api.PaymentResponse;
import com.orderpilot.payment.api.ProcessPaymentRequest;
import com.orderpilot.payment.domain.Payment;
import com.orderpilot.payment.domain.PaymentStatus;
import com.orderpilot.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private PaymentRepository repository;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        repository = mock(PaymentRepository.class);
        service = new PaymentService(repository, new BigDecimal("50000.00"));
    }

    @Test
    void processesSuccessfulPayment() {
        UUID orderId = UUID.randomUUID();
        when(repository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = service.process(new ProcessPaymentRequest(orderId, new BigDecimal("1000.00"), "inr"));

        assertEquals(PaymentStatus.SUCCEEDED, response.status());
        assertEquals("INR", response.currency());
        assertEquals(0, new BigDecimal("1000.00").compareTo(response.amount()));
        assertNotNull(response.providerReference());
        assertTrue(response.providerReference().startsWith("MOCK-"));
        assertNull(response.failureReason());
    }

    @Test
    void declinesPaymentAboveMockLimit() {
        UUID orderId = UUID.randomUUID();
        when(repository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResponse response = service.process(new ProcessPaymentRequest(orderId, new BigDecimal("60000.00"), "INR"));

        assertEquals(PaymentStatus.FAILED, response.status());
        assertNotNull(response.failureReason());
        assertTrue(response.failureReason().contains("50000.00"));
    }

    @Test
    void returnsExistingPaymentIdempotentlyForSameOrderAndAmount() {
        UUID orderId = UUID.randomUUID();
        Payment existing = new Payment(orderId, new BigDecimal("1000.00"), "INR");
        existing.markSucceeded();
        when(repository.findByOrderId(orderId)).thenReturn(Optional.of(existing));

        PaymentResponse response = service.process(new ProcessPaymentRequest(orderId, new BigDecimal("1000"), "inr"));

        assertEquals(existing.getId(), response.id());
        assertEquals(existing.getProviderReference(), response.providerReference());
        assertEquals(PaymentStatus.SUCCEEDED, response.status());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void rejectsExistingPaymentWithDifferentAmount() {
        UUID orderId = UUID.randomUUID();
        Payment existing = new Payment(orderId, new BigDecimal("1000.00"), "INR");
        when(repository.findByOrderId(orderId)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.process(new ProcessPaymentRequest(orderId, new BigDecimal("1200.00"), "INR")));
        assertEquals(409, ex.getStatusCode().value());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void getByOrderThrowsNotFoundWhenMissing() {
        UUID orderId = UUID.randomUUID();
        when(repository.findByOrderId(orderId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.getByOrder(orderId));
        assertEquals(404, ex.getStatusCode().value());
    }
}