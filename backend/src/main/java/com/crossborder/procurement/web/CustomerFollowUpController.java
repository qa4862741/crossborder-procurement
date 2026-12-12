package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.FollowUpService;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customer/follow-ups")
@RequiredArgsConstructor
public class CustomerFollowUpController {

    private final FollowUpService followUpService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<OpsDtos.FollowUpSummary> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return followUpService.listCustomer(currentUser.requireCustomer(), page, size);
    }

    @GetMapping("/{id}")
    public OpsDtos.FollowUpDetail detail(@PathVariable Long id) {
        return followUpService.customerDetail(currentUser.requireCustomer(), id);
    }
}
