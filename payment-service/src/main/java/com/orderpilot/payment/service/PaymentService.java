package com.orderpilot.payment.service;

import com.orderpilot.payment.api.PaymentResponse;
import com.orderpilot.payment.api.ProcessPaymentRequest;
import com.orderpilot.payment.domain.Payment;
import com.orderpilot.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BigDecimal maxAmount;

    public PaymentService(PaymentRepository paymentRepository,
                          @Value("${app.payment.max-amount}") BigDecimal maxAmount) {
        this.paymentRepository = paymentRepository;
        this.maxAmount = maxAmount;
    }

    @Transactional
    public PaymentResponse process(ProcessPaymentRequest request) {
        String currency = request.currency().trim().toUpperCase(Locale.ROOT);

        Optional<Payment> existing = paymentRepository.findByOrderId(request.orderId());
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (payment.getAmount().compareTo(request.amount()) != 0 || !payment.getCurrency().equals(currency)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment for this order already exists with different amount or currency");
            }
            return PaymentResponse.from(payment);
        }

        Payment payment = new Payment(request.orderId(), request.amount(), currency);
        if (request.amount().compareTo(maxAmount) > 0) {
            payment.markFailed("Declined: amount exceeds mock limit of " + maxAmount);
        } else {
            payment.markSucceeded();
        }

        return PaymentResponse.from(paymentRepository.saveAndFlush(payment));
    }

    @Transactional(readOnly = true)
    public PaymentResponse getByOrder(UUID orderId) {
        return paymentRepository.findByOrderId(orderId)
                .map(PaymentResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
    }
}