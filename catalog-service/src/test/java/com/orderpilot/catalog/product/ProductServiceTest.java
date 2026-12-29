package com.orderpilot.catalog.product;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProductServiceTest {

    private ProductRepository productRepository;
    private ProductImageStorage imageStorage;
    private ProductService productService;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        imageStorage = mock(ProductImageStorage.class);
        productService = new ProductService(productRepository, imageStorage);
    }

    @Test
    void listActiveReturnsMappedProducts() {
        Product mouse = product(1L, "Mouse", "Wireless mouse", "1499.00", "INR", null, true);
        when(productRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(mouse));

        List<ProductResponse> products = productService.listActive();

        assertEquals(1, products.size());
        assertEquals(1L, products.get(0).id());
        assertEquals("Mouse", products.get(0).name());
        assertTrue(products.get(0).active());
    }

    @Test
    void listAllReturnsInactiveProductsToo() {
        Product active = product(1L, "Mouse", "Wireless mouse", "1499.00", "INR", null, true);
        Product inactive = product(2L, "Old Keyboard", "Legacy keyboard", "999.00", "INR", null, false);
        when(productRepository.findAllByOrderByNameAsc()).thenReturn(List.of(active, inactive));

        List<ProductResponse> products = productService.listAll();

        assertEquals(2, products.size());
        assertEquals("Mouse", products.get(0).name());
        assertEquals("Old Keyboard", products.get(1).name());
        assertTrue(products.get(0).active());
        assertEquals(false, products.get(1).active());
    }

    @Test
    void setActiveDeactivatesAndReactivatesProduct() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse deactivated = productService.setActive(5L, false);
        assertEquals(false, deactivated.active());

        ProductResponse reactivated = productService.setActive(5L, true);
        assertTrue(reactivated.active());
    }

    @Test
    void setActiveRejectsMissingProduct() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.setActive(99L, false));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void getReturnsProductOrNotFound() {
        Product mouse = product(5L, "Mouse", "Wireless", "1499.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(mouse));

        assertEquals("Mouse", productService.get(5L).name());

        when(productRepository.findById(99L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> productService.get(99L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Product not found", ex.getReason());
    }

    @Test
    void createTrimsInputNormalizesCurrencyAndClearsBlankImageKey() {
        when(productRepository.existsByNameIgnoreCase("Mouse")).thenReturn(false);
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.create(new ProductRequest(
                "  Mouse  ", "  Wireless mouse  ", new BigDecimal("1499.00"), "inr", "   "));

        assertEquals("Mouse", response.name());
        assertEquals("Wireless mouse", response.description());
        assertEquals("INR", response.currency());
        assertNull(response.imageKey());
        assertTrue(response.active());
        assertEquals(0, new BigDecimal("1499.00").compareTo(response.price()));
    }

    @Test
    void createRejectsDuplicateNameIgnoringCase() {
        when(productRepository.existsByNameIgnoreCase("mouse")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.create(new ProductRequest(
                        " mouse ", "desc", new BigDecimal("10.00"), "INR", null)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Product name already exists", ex.getReason());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void updateAllowsSameNameWithDifferentCase() {
        Product product = product(5L, "Mouse", "Old", "1000.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.update(5L, new ProductRequest(
                "mouse", " New description ", new BigDecimal("1299.50"), "usd", " products/5/a.png "));

        assertEquals("mouse", response.name());
        assertEquals("New description", response.description());
        assertEquals("USD", response.currency());
        assertEquals("products/5/a.png", response.imageKey());
        verify(productRepository, never()).existsByNameIgnoreCase(anyString());
    }

    @Test
    void updateRejectsNameTakenByAnotherProduct() {
        Product product = product(5L, "Mouse", "Old", "1000.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(productRepository.existsByNameIgnoreCase("Keyboard")).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.update(5L, new ProductRequest(
                        "Keyboard", "desc", new BigDecimal("10.00"), "INR", null)));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Product name already exists", ex.getReason());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void updateMissingProductIsNotFound() {
        when(productRepository.findById(5L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.update(5L, new ProductRequest(
                        "Mouse", "desc", new BigDecimal("10.00"), "INR", null)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void createImageUploadUrlDelegatesForExistingProduct() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(imageStorage.createUploadUrl(5L, "image/png"))
                .thenReturn(new ImageUploadUrlResponse("http://upload", "products/5/key.png", 600));

        ImageUploadUrlResponse response = productService.createImageUploadUrl(5L, "image/png");

        assertEquals("http://upload", response.uploadUrl());
        assertEquals("products/5/key.png", response.objectKey());
        assertEquals(600, response.expiresInSeconds());
        verify(imageStorage).createUploadUrl(5L, "image/png");
    }

    @Test
    void createImageUploadUrlRejectsMissingProduct() {
        when(productRepository.findById(5L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.createImageUploadUrl(5L, "image/png"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(imageStorage);
    }

    @Test
    void setImageRejectsKeyOutsideProductPrefix() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.setImage(5L, "products/6/key.png"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("imageKey must start with products/5/", ex.getReason());
        verify(imageStorage, never()).headObject(anyString());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void setImageRejectsMissingStorageObject() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(imageStorage.headObject("products/5/key.png")).thenReturn(null);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.setImage(5L, "products/5/key.png"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Image object does not exist in storage", ex.getReason());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void setImageRejectsOversizedStorageObject() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(imageStorage.headObject("products/5/key.png"))
                .thenReturn(new ProductImageStorage.ObjectMetadata(ProductService.MAX_IMAGE_BYTES + 1, "image/png"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.setImage(5L, "products/5/key.png"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Image must be 5 MB or smaller", ex.getReason());
        verify(productRepository, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void setImageUpdatesProductWhenObjectExists() {
        Product product = product(5L, "Mouse", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(product));
        when(imageStorage.headObject("products/5/key.png"))
                .thenReturn(new ProductImageStorage.ObjectMetadata(1024, "image/png"));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.setImage(5L, "  products/5/key.png ");

        assertEquals("products/5/key.png", response.imageKey());
        verify(imageStorage).headObject("products/5/key.png");
    }

    @Test
    void getImageUrlReturnsPresignedDownloadOrNotFound() {
        Product withImage = product(5L, "Mouse", "desc", "10.00", "INR", "products/5/key.png", true);
        when(productRepository.findById(5L)).thenReturn(Optional.of(withImage));
        when(imageStorage.createDownloadUrl("products/5/key.png"))
                .thenReturn(new ProductImageStorage.DownloadUrl("http://download", 600));

        ProductImageUrlResponse response = productService.getImageUrl(5L);
        assertEquals("http://download", response.url());
        assertEquals(600, response.expiresInSeconds());

        Product withoutImage = product(6L, "Keyboard", "desc", "10.00", "INR", null, true);
        when(productRepository.findById(6L)).thenReturn(Optional.of(withoutImage));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> productService.getImageUrl(6L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Product has no image", ex.getReason());

        when(productRepository.findById(anyLong())).thenReturn(Optional.empty());
        ResponseStatusException missing = assertThrows(ResponseStatusException.class,
                () -> productService.getImageUrl(7L));
        assertEquals("Product not found", missing.getReason());
    }

    private Product product(Long id, String name, String description, String price, String currency,
                            String imageKey, boolean active) {
        Product product = new Product(name, description, new BigDecimal(price), currency, imageKey, active);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }
}
