package com.orderpilot.catalog.product;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public List<ProductResponse> list() {
        return productService.listActive();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductResponse> listAll() {
        return productService.listAll();
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id) {
        return productService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @PutMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductResponse setActive(@PathVariable Long id, @Valid @RequestBody ProductActiveRequest request) {
        return productService.setActive(id, request.active());
    }

    @PostMapping("/{id}/image-upload-url")
    @PreAuthorize("hasRole('ADMIN')")
    public ImageUploadUrlResponse createImageUploadUrl(@PathVariable Long id,
                                                      @Valid @RequestBody ImageUploadUrlRequest request) {
        return productService.createImageUploadUrl(id, request.contentType());
    }

    @PutMapping("/{id}/image")
    @PreAuthorize("hasRole('ADMIN')")
    public ProductResponse setImage(@PathVariable Long id, @Valid @RequestBody SetProductImageRequest request) {
        return productService.setImage(id, request.imageKey());
    }

    @GetMapping("/{id}/image-url")
    public ProductImageUrlResponse getImageUrl(@PathVariable Long id) {
        return productService.getImageUrl(id);
    }
}