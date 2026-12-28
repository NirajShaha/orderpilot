package com.orderpilot.inventory.stock;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryItemRepository inventoryItemRepository;
    private final StockReservationRepository stockReservationRepository;

    public InventoryService(InventoryItemRepository inventoryItemRepository,
                            StockReservationRepository stockReservationRepository) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.stockReservationRepository = stockReservationRepository;
    }

    @Transactional(readOnly = true)
    public StockResponse getStock(Long productId) {
        return inventoryItemRepository.findById(productId)
                .map(StockResponse::from)
                .orElseGet(() -> StockResponse.empty(productId));
    }

    @Transactional
    public StockResponse setAvailable(Long productId, SetStockRequest request) {
        InventoryItem item = inventoryItemRepository.findById(productId)
                .orElseGet(() -> new InventoryItem(productId, 0, 0));
        item.updateAvailableQuantity(request.availableQuantity());
        return StockResponse.from(inventoryItemRepository.saveAndFlush(item));
    }

    @Transactional
    public ReservationResponse reserve(UUID orderId, Long productId, int quantity) {
        Optional<StockReservation> existing = stockReservationRepository.findByOrderIdAndProductId(orderId, productId);
        if (existing.isPresent()) {
            StockReservation reservation = existing.get();
            if (reservation.getStatus() != ReservationStatus.RESERVED || reservation.getQuantity() != quantity) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation already exists with different state");
            }
            return ReservationResponse.from(reservation);
        }

        InventoryItem item = inventoryItemRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock for product " + productId));
        if (!item.hasEnoughAvailable(quantity)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock for product " + productId);
        }

        item.reserve(quantity);
        inventoryItemRepository.save(item);

        StockReservation reservation = new StockReservation(orderId, productId, quantity);
        return ReservationResponse.from(stockReservationRepository.saveAndFlush(reservation));
    }

    @Transactional
    public ReservationResponse release(UUID orderId, Long productId) {
        return releaseReservation(findReservation(orderId, productId));
    }

    @Transactional
    public Optional<ReservationResponse> releaseIfPresent(UUID orderId, Long productId) {
        Optional<StockReservation> reservation = stockReservationRepository.findByOrderIdAndProductId(orderId, productId);
        if (reservation.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(releaseReservation(reservation.get()));
    }

    private ReservationResponse releaseReservation(StockReservation reservation) {
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return ReservationResponse.from(reservation);
        }
        if (reservation.getStatus() == ReservationStatus.COMMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation is already committed");
        }

        InventoryItem item = inventoryItemRepository.findByProductIdForUpdate(reservation.getProductId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Inventory record not found"));
        if (item.getReservedQuantity() < reservation.getQuantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reserved quantity is inconsistent");
        }

        item.release(reservation.getQuantity());
        inventoryItemRepository.save(item);
        reservation.markReleased();
        stockReservationRepository.saveAndFlush(reservation);
        return ReservationResponse.from(reservation);
    }

        @Transactional
    public ReservationResponse commit(UUID orderId, Long productId) {
        return commitReservation(findReservation(orderId, productId));
    }

    @Transactional
    public Optional<ReservationResponse> commitIfPresent(UUID orderId, Long productId) {
        Optional<StockReservation> reservation = stockReservationRepository.findByOrderIdAndProductId(orderId, productId);
        if (reservation.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(commitReservation(reservation.get()));
    }

    private ReservationResponse commitReservation(StockReservation reservation) {
        if (reservation.getStatus() == ReservationStatus.COMMITTED) {
            return ReservationResponse.from(reservation);
        }
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reservation was already released");
        }

        InventoryItem item = inventoryItemRepository.findByProductIdForUpdate(reservation.getProductId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Inventory record not found"));
        if (item.getReservedQuantity() < reservation.getQuantity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reserved quantity is inconsistent");
        }

        item.commit(reservation.getQuantity());
        inventoryItemRepository.save(item);
        reservation.markCommitted();
        stockReservationRepository.saveAndFlush(reservation);
        return ReservationResponse.from(reservation);
    }

    private StockReservation findReservation(UUID orderId, Long productId) {
        return stockReservationRepository.findByOrderIdAndProductId(orderId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservation not found"));
    }
}