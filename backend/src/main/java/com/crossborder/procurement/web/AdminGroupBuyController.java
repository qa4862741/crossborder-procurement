package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupScope;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.GroupBuyService;
import com.crossborder.procurement.web.dto.AdminDtos;
import com.crossborder.procurement.web.dto.GroupDtos;
import com.crossborder.procurement.web.dto.OpsDtos;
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
@RequestMapping("/api/admin/group-buys")
@RequiredArgsConstructor
public class AdminGroupBuyController {

    private final GroupBuyService groupBuyService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<GroupDtos.Summary> list(
            @RequestParam(required = false) GroupBuyStatus status,
            @RequestParam(required = false) GroupScope scope,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return groupBuyService.adminList(status, q, scope, page, size);
    }

    @PostMapping
    public GroupDtos.Detail create(@Valid @RequestBody GroupDtos.SaveRequest request) {
        return groupBuyService.createDraft(currentUser.require(), request);
    }

    @GetMapping("/{id}")
    public GroupDtos.Detail detail(@PathVariable Long id) {
        return groupBuyService.adminDetail(id);
    }

    @PutMapping("/{id}")
    public GroupDtos.Detail update(@PathVariable Long id,
                                   @Valid @RequestBody GroupDtos.SaveRequest request) {
        return groupBuyService.updateDraft(currentUser.require(), id, request);
    }

    @PostMapping("/{id}/publish")
    public GroupDtos.Detail publish(@PathVariable Long id) {
        return groupBuyService.publish(currentUser.require(), id);
    }

    @PostMapping("/{id}/cancel")
    public GroupDtos.Detail cancel(@PathVariable Long id,
                                   @Valid @RequestBody OpsDtos.ReasonRequest request) {
        return groupBuyService.cancel(currentUser.require(), id, request.reason());
    }

    @PostMapping("/{id}/close")
    public GroupDtos.Detail close(@PathVariable Long id) {
        groupBuyService.closeIfDue(id);
        return groupBuyService.adminDetail(id);
    }

    @PostMapping("/{id}/result")
    public GroupDtos.Detail result(@PathVariable Long id,
                                   @Valid @RequestBody GroupDtos.ResultRequest request) {
        return groupBuyService.result(currentUser.require(), id, request.formed(), request.reason());
    }

    @PostMapping("/{id}/participations/{participationId}/approve-withdrawal")
    public GroupDtos.Detail approveWithdrawal(@PathVariable Long id, @PathVariable Long participationId,
                                              @Valid @RequestBody AdminDtos.WithdrawalApprovalRequest request) {
        return groupBuyService.approveWithdrawal(currentUser.require(), id, participationId,
                request.quantity(), request.reason());
    }
}
