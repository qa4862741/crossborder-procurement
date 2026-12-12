package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.ExceptionService;
import com.crossborder.procurement.service.FollowUpService;
import com.crossborder.procurement.web.dto.OpsDtos;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminOpsController {

    private final FollowUpService followUpService;
    private final ExceptionService exceptionService;
    private final CurrentUser currentUser;

    @GetMapping("/follow-ups")
    public PageResponse<OpsDtos.FollowUpSummary> followUps(
            @RequestParam(required = false) FollowUpStage stage,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return followUpService.adminList(stage, q, page, size);
    }

    @GetMapping("/follow-ups/{id}")
    public OpsDtos.FollowUpDetail followUp(@PathVariable Long id) {
        return followUpService.adminDetail(currentUser.require(), id);
    }

    @PostMapping("/follow-ups/{id}/release")
    public OpsDtos.FollowUpDetail release(@PathVariable Long id,
                                          @RequestBody OpsDtos.ReleaseRequest request) {
        return followUpService.release(currentUser.require(), id, request);
    }

    @PostMapping("/follow-ups/{id}/start-procurement")
    public OpsDtos.FollowUpDetail startProcurement(@PathVariable Long id,
                                                   @RequestBody(required = false) OpsDtos.NoteRequest request) {
        return followUpService.startProcurement(currentUser.require(), id,
                request == null ? null : request.note());
    }

    @PostMapping("/follow-ups/{id}/qc")
    public OpsDtos.FollowUpDetail qc(@PathVariable Long id,
                                     @Valid @RequestBody OpsDtos.QcRequest request) {
        return followUpService.recordQc(currentUser.require(), id, request);
    }

    @PostMapping("/follow-ups/{id}/ship")
    public OpsDtos.FollowUpDetail ship(@PathVariable Long id,
                                       @Valid @RequestBody OpsDtos.ShipRequest request) {
        return followUpService.ship(currentUser.require(), id, request);
    }

    @PostMapping("/follow-ups/{id}/deliver")
    public OpsDtos.FollowUpDetail deliver(@PathVariable Long id,
                                          @RequestBody(required = false) OpsDtos.NoteRequest request) {
        return followUpService.deliver(currentUser.require(), id, request == null ? null : request.note());
    }

    @PostMapping("/follow-ups/{id}/close")
    public OpsDtos.FollowUpDetail close(@PathVariable Long id,
                                        @RequestBody(required = false) OpsDtos.NoteRequest request) {
        return followUpService.close(currentUser.require(), id, request == null ? null : request.note());
    }

    @PostMapping("/follow-ups/{id}/cancel")
    public OpsDtos.FollowUpDetail cancel(@PathVariable Long id,
                                         @Valid @RequestBody OpsDtos.ReasonRequest request) {
        return followUpService.cancel(currentUser.require(), id, request.reason());
    }

    @PostMapping("/exceptions")
    public OpsDtos.ExceptionView createException(@Valid @RequestBody OpsDtos.ExceptionCreateRequest request) {
        return exceptionService.create(currentUser.require(), request);
    }

    @GetMapping("/exceptions")
    public PageResponse<OpsDtos.ExceptionView> exceptions(
            @RequestParam(required = false) ExceptionStatus status,
            @RequestParam(required = false) ExceptionType type,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return exceptionService.adminList(status, type, q, page, size);
    }

    @GetMapping("/exceptions/{id}")
    public OpsDtos.ExceptionView exception(@PathVariable Long id) {
        return exceptionService.adminDetail(currentUser.require(), id);
    }

    @PostMapping("/exceptions/{id}/resolve")
    public OpsDtos.ExceptionView resolve(@PathVariable Long id,
                                         @Valid @RequestBody OpsDtos.ExceptionResolveRequest request) {
        return exceptionService.resolve(currentUser.require(), id, request);
    }
}
