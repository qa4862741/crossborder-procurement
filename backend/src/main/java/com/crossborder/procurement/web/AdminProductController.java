package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.ProductStatus;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.ProductService;
import com.crossborder.procurement.web.dto.ProductDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<ProductDtos.View> list(
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.adminList(status, q, page, size);
    }

    @GetMapping("/{id}")
    public ProductDtos.View detail(@PathVariable Long id) {
        return productService.adminDetail(id);
    }

    @PostMapping
    public ProductDtos.View create(@Valid @RequestBody ProductDtos.SaveRequest request) {
        return productService.create(currentUser.require(), request);
    }

    @PutMapping("/{id}")
    public ProductDtos.View update(@PathVariable Long id,
                                   @Valid @RequestBody ProductDtos.SaveRequest request) {
        return productService.update(currentUser.require(), id, request);
    }

    @PostMapping("/{id}/publish")
    public ProductDtos.View publish(@PathVariable Long id) {
        return productService.publish(currentUser.require(), id);
    }

    @PostMapping("/{id}/archive")
    public ProductDtos.View archive(@PathVariable Long id) {
        return productService.archive(currentUser.require(), id);
    }
}
