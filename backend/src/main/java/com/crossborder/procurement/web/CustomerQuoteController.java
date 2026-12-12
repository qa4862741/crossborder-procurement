package com.crossborder.procurement.web;

import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.QuoteService;
import com.crossborder.procurement.web.dto.QuoteDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customer/quotes")
@RequiredArgsConstructor
public class CustomerQuoteController {

    private final QuoteService quoteService;
    private final CurrentUser currentUser;

    @GetMapping("/{id}")
    public QuoteDtos.Detail detail(@PathVariable Long id) {
        return quoteService.customerDetail(currentUser.requireCustomer(), id);
    }

    @PostMapping("/{id}/accept")
    public QuoteDtos.AcceptanceView accept(
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody QuoteDtos.AcceptRequest request) {
        return quoteService.accept(currentUser.requireCustomer(), id, request, idempotencyKey);
    }

    @PostMapping("/{id}/request-adjustment")
    public void requestAdjustment(@PathVariable Long id,
                                  @Valid @RequestBody QuoteDtos.AdjustmentRequest request) {
        quoteService.requestAdjustment(currentUser.requireCustomer(), id, request.note());
    }

    @PostMapping("/{id}/decline")
    public void decline(@PathVariable Long id,
                        @RequestBody(required = false) QuoteDtos.DeclineRequest request) {
        quoteService.decline(currentUser.requireCustomer(), id, request == null ? null : request.reason());
    }
}
