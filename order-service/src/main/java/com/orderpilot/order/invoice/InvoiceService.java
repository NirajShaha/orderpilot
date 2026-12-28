package com.orderpilot.order.invoice;

import com.orderpilot.order.domain.Order;
import com.orderpilot.order.domain.OrderStatus;
import com.orderpilot.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class InvoiceService {

    private final OrderRepository orderRepository;
    private final InvoicePdfGenerator pdfGenerator;
    private final InvoiceStorage invoiceStorage;

    public InvoiceService(OrderRepository orderRepository,
                          InvoicePdfGenerator pdfGenerator,
                          InvoiceStorage invoiceStorage) {
        this.orderRepository = orderRepository;
        this.pdfGenerator = pdfGenerator;
        this.invoiceStorage = invoiceStorage;
    }

    @Transactional
    public InvoiceUrlResponse getOrCreateInvoiceUrl(UUID orderId, UUID userId, boolean admin) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!admin && !order.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invoice is available only for confirmed orders");
        }

        if (order.getInvoiceKey() == null || order.getInvoiceKey().isBlank()) {
            byte[] pdf = pdfGenerator.generate(order);
            String objectKey = invoiceStorage.uploadInvoice(order.getId(), pdf);
            order.setInvoiceKey(objectKey);
            orderRepository.saveAndFlush(order);
        }

        InvoiceStorage.DownloadUrl downloadUrl = invoiceStorage.createDownloadUrl(order.getInvoiceKey());
        return new InvoiceUrlResponse(downloadUrl.url(), downloadUrl.expiresInSeconds(), order.getInvoiceKey());
    }
}