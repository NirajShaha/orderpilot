package com.orderpilot.catalog.product;

import com.orderpilot.catalog.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

    static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private final ProductRepository productRepository;
    private final ProductImageStorage imageStorage;

    public ProductService(ProductRepository productRepository, ProductImageStorage imageStorage) {
        this.productRepository = productRepository;
        this.imageStorage = imageStorage;
    }

    @Cacheable(cacheNames = CacheConfig.PRODUCTS_CACHE, key = "'all'")
    @Transactional(readOnly = true)
    public List<ProductResponse> listActive() {
        List<ProductResponse> products = productRepository.findByActiveTrueOrderByNameAsc()
                .stream()
                .map(ProductResponse::from)
                .toList();
        return new ArrayList<>(products);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listAll() {
        return productRepository.findAllByOrderByNameAsc()
                .stream()
                .map(ProductResponse::from)
                .toList();
    }

    @Cacheable(cacheNames = CacheConfig.PRODUCT_CACHE, key = "#id")
    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return ProductResponse.from(find(id));
    }

    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS_CACHE, CacheConfig.PRODUCT_CACHE}, allEntries = true)
    @Transactional
    public ProductResponse setActive(Long id, boolean active) {
        Product product = find(id);
        product.setActive(active);
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS_CACHE, CacheConfig.PRODUCT_CACHE}, allEntries = true)
    @Transactional
    public ProductResponse create(ProductRequest request) {
        String name = request.name().trim();
        if (productRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product name already exists");
        }

        Product product = new Product(
                name,
                request.description().trim(),
                request.price(),
                request.currency().toUpperCase(Locale.ROOT),
                trimToNull(request.imageKey()),
                true
        );
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS_CACHE, CacheConfig.PRODUCT_CACHE}, allEntries = true)
    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = find(id);
        String name = request.name().trim();
        if (!product.getName().equalsIgnoreCase(name) && productRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product name already exists");
        }

        product.update(
                name,
                request.description().trim(),
                request.price(),
                request.currency().toUpperCase(Locale.ROOT),
                trimToNull(request.imageKey())
        );
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional(readOnly = true)
    public ImageUploadUrlResponse createImageUploadUrl(Long productId, String contentType) {
        find(productId);
        return imageStorage.createUploadUrl(productId, contentType);
    }

    @CacheEvict(cacheNames = {CacheConfig.PRODUCTS_CACHE, CacheConfig.PRODUCT_CACHE}, allEntries = true)
    @Transactional
    public ProductResponse setImage(Long productId, String imageKey) {
        Product product = find(productId);
        String normalizedKey = imageKey.trim();
        String expectedPrefix = "products/" + productId + "/";
        if (!normalizedKey.startsWith(expectedPrefix)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "imageKey must start with " + expectedPrefix);
        }
        ProductImageStorage.ObjectMetadata metadata = imageStorage.headObject(normalizedKey);
        if (metadata == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image object does not exist in storage");
        }
        if (metadata.sizeBytes() > MAX_IMAGE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be 5 MB or smaller");
        }
        product.updateImageKey(normalizedKey);
        return ProductResponse.from(productRepository.saveAndFlush(product));
    }

    @Transactional(readOnly = true)
    public ProductImageUrlResponse getImageUrl(Long productId) {
        Product product = find(productId);
        if (product.getImageKey() == null || product.getImageKey().isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product has no image");
        }
        ProductImageStorage.DownloadUrl downloadUrl = imageStorage.createDownloadUrl(product.getImageKey());
        return new ProductImageUrlResponse(downloadUrl.url(), downloadUrl.expiresInSeconds());
    }

    private Product find(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}