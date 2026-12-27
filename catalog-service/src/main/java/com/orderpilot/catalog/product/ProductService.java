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

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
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

    @Cacheable(cacheNames = CacheConfig.PRODUCT_CACHE, key = "#id")
    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return ProductResponse.from(find(id));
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