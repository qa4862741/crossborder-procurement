package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.DemandService;
import com.crossborder.procurement.web.dto.DemandDtos;
import com.crossborder.procurement.web.dto.OpsDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customer/demands")
@RequiredArgsConstructor
public class CustomerDemandController {

    private final DemandService demandService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<DemandDtos.Summary> list(
            @RequestParam(required = false) DemandStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AuthUser user = currentUser.requireCustomer();
        return demandService.listCustomer(user, status, page, size);
    }

    @PostMapping
    public DemandDtos.Detail create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody DemandDtos.CreateRequest request) {
        AuthUser user = currentUser.requireCustomer();
        return demandService.create(user, request, idempotencyKey);
    }

    @GetMapping("/{id}")
    public DemandDtos.Detail detail(@PathVariable Long id) {
        return demandService.customerDetail(currentUser.requireCustomer(), id);
    }

    @PutMapping("/{id}")
    public DemandDtos.Detail update(@PathVariable Long id,
                                    @Valid @RequestBody DemandDtos.UpdateRequest request) {
        return demandService.update(currentUser.requireCustomer(), id, request);
    }

    @PostMapping("/{id}/messages")
    public DemandDtos.Detail supplement(@PathVariable Long id,
                                        @Valid @RequestBody DemandDtos.MessageRequest request) {
        return demandService.supplement(currentUser.requireCustomer(), id, request);
    }

    @PostMapping("/{id}/cancel")
    public DemandDtos.Detail cancel(@PathVariable Long id,
                                    @Valid @RequestBody OpsDtos.ReasonRequest request) {
        return demandService.cancel(currentUser.requireCustomer(), id, request.reason());
    }
}
