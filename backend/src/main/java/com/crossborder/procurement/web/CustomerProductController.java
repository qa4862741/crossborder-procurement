package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.service.ProductService;
import com.crossborder.procurement.web.dto.ProductDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/customer/products")
@RequiredArgsConstructor
public class CustomerProductController {

    private final ProductService productService;

    @GetMapping
    public PageResponse<ProductDtos.View> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return productService.customerList(q, category, page, size);
    }

    @GetMapping("/categories")
    public List<String> categories() {
        return productService.customerCategories();
    }

    @GetMapping("/{id}")
    public ProductDtos.View detail(@PathVariable Long id) {
        return productService.customerDetail(id);
    }
}
