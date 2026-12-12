package com.crossborder.procurement.service;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Centralises ownership checks. Controllers must never rely on the UI hiding
 * buttons: every entry point resolves entities through these methods.
 */
@Service
@RequiredArgsConstructor
public class AccessService {

    private final DemandRepository demandRepository;
    private final QuoteRepository quoteRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final GroupParticipationRepository participationRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final ExceptionCaseRepository exceptionCaseRepository;

    public Demand customerDemand(Long id, AuthUser user) {
        return demandRepository.findByIdAndCustomerId(id, user.customerId())
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
    }

    public Demand staffDemand(Long id) {
        return demandRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("需求不存在"));
    }

    public Quote customerQuote(Long quoteId, AuthUser user) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在或无权访问"));
        customerDemand(quote.getDemandId(), user);
        return quote;
    }

    public Quote staffQuote(Long quoteId) {
        return quoteRepository.findById(quoteId)
                .orElseThrow(() -> ApiException.notFound("报价不存在"));
    }

    public GroupBuy customerGroup(Long groupId, AuthUser user) {
        GroupBuy group = groupBuyRepository.findById(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在或无权访问"));
        if (group.getStatus() == com.crossborder.procurement.domain.enums.GroupBuyStatus.DRAFT) {
            throw ApiException.notFound("拼单不存在或无权访问");
        }
        return group;
    }

    public GroupBuy staffGroup(Long groupId) {
        return groupBuyRepository.findById(groupId)
                .orElseThrow(() -> ApiException.notFound("拼单不存在"));
    }

    public GroupParticipation customerParticipation(Long participationId, AuthUser user) {
        GroupParticipation participation = participationRepository.findById(participationId)
                .orElseThrow(() -> ApiException.notFound("参与记录不存在或无权访问"));
        if (!participation.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("参与记录不存在或无权访问");
        }
        return participation;
    }

    public FollowUpOrder customerFollowUp(Long id, AuthUser user) {
        return followUpOrderRepository.findByIdAndCustomerId(id, user.customerId())
                .orElseThrow(() -> ApiException.notFound("跟进单不存在或无权访问"));
    }

    public FollowUpOrder staffFollowUp(Long id) {
        return followUpOrderRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("跟进单不存在"));
    }

    public ExceptionCase customerException(Long id, AuthUser user) {
        ExceptionCase item = exceptionCaseRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("异常记录不存在或无权访问"));
        if (!item.getCustomerId().equals(user.customerId())) {
            throw ApiException.notFound("异常记录不存在或无权访问");
        }
        return item;
    }

    public ExceptionCase staffException(Long id) {
        return exceptionCaseRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("异常记录不存在"));
    }

    public void assertCustomerOwnsDemand(Long demandId, Long customerId) {
        if (demandId == null) {
            return;
        }
        demandRepository.findByIdAndCustomerId(demandId, customerId)
                .orElseThrow(() -> ApiException.notFound("需求不存在或无权访问"));
    }
}
