package com.crossborder.procurement.web;

import com.crossborder.procurement.common.PageResponse;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.ExceptionService;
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
@RequestMapping("/api/customer/exceptions")
@RequiredArgsConstructor
public class CustomerExceptionController {

    private final ExceptionService exceptionService;
    private final CurrentUser currentUser;

    @GetMapping
    public PageResponse<OpsDtos.ExceptionView> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return exceptionService.listCustomer(currentUser.requireCustomer(), page, size);
    }

    @GetMapping("/{id}")
    public OpsDtos.ExceptionView detail(@PathVariable Long id) {
        return exceptionService.customerDetail(currentUser.requireCustomer(), id);
    }

    @PostMapping
    public OpsDtos.ExceptionView create(@Valid @RequestBody OpsDtos.ExceptionCreateRequest request) {
        return exceptionService.create(currentUser.requireCustomer(), request);
    }

    @PostMapping("/{id}/feedback")
    public OpsDtos.ExceptionView feedback(@PathVariable Long id,
                                          @Valid @RequestBody OpsDtos.ExceptionFeedbackRequest request) {
        AuthUser user = currentUser.requireCustomer();
        return exceptionService.feedback(user, id, request);
    }
}
