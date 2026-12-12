package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.AdminService;
import com.crossborder.procurement.service.DemandService;
import com.crossborder.procurement.service.MetricsService;
import com.crossborder.procurement.service.QuoteService;
import com.crossborder.procurement.service.QuoteShippingStandardService;
import com.crossborder.procurement.web.dto.AdminDtos;
import com.crossborder.procurement.web.dto.DemandDtos;
import com.crossborder.procurement.web.dto.OpsDtos;
import com.crossborder.procurement.web.dto.QuoteDtos;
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
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final DemandService demandService;
    private final QuoteService quoteService;
    private final QuoteShippingStandardService shippingStandardService;
    private final MetricsService metricsService;
    private final CurrentUser currentUser;

    @GetMapping("/workbench")
    public OpsDtos.WorkbenchView workbench() {
        return adminService.workbench();
    }

    @GetMapping("/metrics")
    public OpsDtos.MetricsView metrics() {
        return metricsService.metrics();
    }

    @GetMapping("/demands")
    public PageResponse<DemandDtos.Summary> demands(
            @RequestParam(required = false) DemandStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return adminService.listDemands(status, q, page, size);
    }

    @GetMapping("/demands/{id}")
    public AdminDtos.AdminDemandDetail demand(@PathVariable Long id) {
        return adminService.demandDetail(currentUser.require(), id);
    }

    @PostMapping("/demands/{id}/request-info")
    public DemandDtos.Detail requestInfo(@PathVariable Long id,
                                         @Valid @RequestBody OpsDtos.TextRequest request) {
        return demandService.requestInfo(currentUser.require(), id, request.content());
    }

    @PostMapping("/demands/{id}/notes")
    public DemandDtos.Detail addNote(@PathVariable Long id,
                                     @Valid @RequestBody OpsDtos.TextRequest request) {
        return demandService.addInternalNote(currentUser.require(), id, request.content());
    }

    @PutMapping("/demands/{id}/sourcing")
    public AdminDtos.AdminDemandDetail sourcing(@PathVariable Long id,
                                                @Valid @RequestBody AdminDtos.SourcingRequest request) {
        return adminService.upsertSourcing(currentUser.require(), id, request);
    }

    @PostMapping("/demands/{id}/quotes")
    public QuoteDtos.Detail createQuoteDraft(@PathVariable Long id,
                                             @Valid @RequestBody QuoteDtos.SaveRequest request) {
        return quoteService.createDraft(currentUser.require(), id, request);
    }

    @GetMapping("/quotes/{id}")
    public QuoteDtos.Detail quote(@PathVariable Long id) {
        return quoteService.staffDetail(id);
    }

    @PutMapping("/quotes/{id}")
    public QuoteDtos.Detail updateQuoteDraft(@PathVariable Long id,
                                             @Valid @RequestBody QuoteDtos.SaveRequest request) {
        return quoteService.updateDraft(currentUser.require(), id, request);
    }

    @PostMapping("/quotes/{id}/publish")
    public QuoteDtos.Detail publishQuote(@PathVariable Long id) {
        return quoteService.publish(currentUser.require(), id);
    }

    @PostMapping("/quotes/{id}/withdraw")
    public QuoteDtos.Detail withdrawQuote(@PathVariable Long id,
                                          @Valid @RequestBody QuoteDtos.WithdrawRequest request) {
        return quoteService.withdraw(currentUser.require(), id, request.reason());
    }

    @PutMapping("/quotes/{id}/shipping-standard")
    public QuoteDtos.ShippingStandardView saveShippingStandard(
            @PathVariable Long id,
            @Valid @RequestBody QuoteDtos.ShippingStandardSaveRequest request) {
        return shippingStandardService.save(currentUser.require(), id, request);
    }
}
