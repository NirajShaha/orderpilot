package com.orderpilot.inventory.stock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InventoryServiceTest {

    private InventoryItemRepository itemRepository;
    private StockReservationRepository reservationRepository;
    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        itemRepository = mock(InventoryItemRepository.class);
        reservationRepository = mock(StockReservationRepository.class);
        inventoryService = new InventoryService(itemRepository, reservationRepository);
    }

    @Test
    void reserveMovesAvailableToReserved() {
        UUID orderId = UUID.randomUUID();
        InventoryItem item = new InventoryItem(1L, 10, 0);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.empty());
        when(itemRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(reservationRepository.saveAndFlush(any(StockReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = inventoryService.reserve(orderId, 1L, 3);

        assertEquals(ReservationStatus.RESERVED, response.status());
        assertEquals(3, response.quantity());
        assertEquals(7, item.getAvailableQuantity());
        assertEquals(3, item.getReservedQuantity());
        verify(itemRepository).save(item);
        verify(reservationRepository).saveAndFlush(any(StockReservation.class));
    }

    @Test
    void reserveIsIdempotentForSameOrderProductAndQuantity() {
        UUID orderId = UUID.randomUUID();
        StockReservation existing = new StockReservation(orderId, 1L, 3);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.of(existing));

        ReservationResponse response = inventoryService.reserve(orderId, 1L, 3);

        assertEquals(ReservationStatus.RESERVED, response.status());
        assertEquals(3, response.quantity());
        verifyNoInteractions(itemRepository);
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void reserveRejectsExistingReservationWithDifferentQuantity() {
        UUID orderId = UUID.randomUUID();
        StockReservation existing = new StockReservation(orderId, 1L, 3);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.reserve(orderId, 1L, 4));
        assertEquals(409, ex.getStatusCode().value());
        verifyNoInteractions(itemRepository);
    }

    @Test
    void reserveRejectsInsufficientStock() {
        UUID orderId = UUID.randomUUID();
        InventoryItem item = new InventoryItem(1L, 2, 0);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.empty());
        when(itemRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(item));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.reserve(orderId, 1L, 3));
        assertEquals(409, ex.getStatusCode().value());
        assertEquals(2, item.getAvailableQuantity());
        verify(itemRepository, never()).save(any());
    }

    @Test
    void releaseReturnsReservedStockToAvailable() {
        UUID orderId = UUID.randomUUID();
        StockReservation reservation = new StockReservation(orderId, 1L, 3);
        InventoryItem item = new InventoryItem(1L, 7, 3);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.of(reservation));
        when(itemRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(reservationRepository.saveAndFlush(any(StockReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = inventoryService.release(orderId, 1L);

        assertEquals(ReservationStatus.RELEASED, response.status());
        assertEquals(10, item.getAvailableQuantity());
        assertEquals(0, item.getReservedQuantity());
    }

    @Test
    void releaseIfPresentIgnoresMissingReservation() {
        UUID orderId = UUID.randomUUID();
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.empty());

        assertTrue(inventoryService.releaseIfPresent(orderId, 1L).isEmpty());
        verifyNoInteractions(itemRepository);
    }

    @Test
    void commitRemovesReservedStockWithoutReturningItToAvailable() {
        UUID orderId = UUID.randomUUID();
        StockReservation reservation = new StockReservation(orderId, 1L, 3);
        InventoryItem item = new InventoryItem(1L, 7, 3);
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.of(reservation));
        when(itemRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(reservationRepository.saveAndFlush(any(StockReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = inventoryService.commit(orderId, 1L);

        assertEquals(ReservationStatus.COMMITTED, response.status());
        assertEquals(7, item.getAvailableQuantity());
        assertEquals(0, item.getReservedQuantity());
    }

    @Test
    void commitRejectsAlreadyReleasedReservation() {
        UUID orderId = UUID.randomUUID();
        StockReservation reservation = new StockReservation(orderId, 1L, 3);
        reservation.markReleased();
        when(reservationRepository.findByOrderIdAndProductId(orderId, 1L)).thenReturn(Optional.of(reservation));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> inventoryService.commit(orderId, 1L));
        assertEquals(409, ex.getStatusCode().value());
        verifyNoInteractions(itemRepository);
    }
}