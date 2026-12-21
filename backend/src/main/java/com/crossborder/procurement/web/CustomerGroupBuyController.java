package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupScope;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.GroupBuyService;
import com.crossborder.procurement.web.dto.GroupDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/customer/group-buys")
@RequiredArgsConstructor
public class CustomerGroupBuyController {

    private final GroupBuyService groupBuyService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<GroupDtos.Summary> list(
            @RequestParam(required = false) GroupBuyStatus status,
            @RequestParam(required = false) GroupScope scope,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return groupBuyService.customerList(currentUser.requireCustomer(), status, scope, page, size);
    }

    @GetMapping("/{id}")
    public GroupDtos.Detail detail(@PathVariable Long id) {
        return groupBuyService.customerDetail(currentUser.requireCustomer(), id);
    }

    @PostMapping("/{id}/participate")
    public GroupDtos.Detail join(
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody GroupDtos.JoinRequest request) {
        AuthUser user = currentUser.requireCustomer();
        return groupBuyService.join(user, id, request, idempotencyKey);
    }

    @PutMapping("/{id}/participations/{participationId}")
    public GroupDtos.Detail updateQuantity(@PathVariable Long id, @PathVariable Long participationId,
                                           @Valid @RequestBody GroupDtos.UpdateRequest request) {
        return groupBuyService.updateParticipation(currentUser.requireCustomer(), id, participationId, request);
    }

    @DeleteMapping("/{id}/participations/{participationId}")
    public GroupDtos.Detail withdraw(@PathVariable Long id, @PathVariable Long participationId) {
        return groupBuyService.withdraw(currentUser.requireCustomer(), id);
    }
}
