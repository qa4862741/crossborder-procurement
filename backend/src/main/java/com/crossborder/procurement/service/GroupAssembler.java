package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.GroupResult;
import com.crossborder.procurement.domain.enums.GroupScope;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.GroupDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GroupAssembler {

    private final GroupParticipationRepository participationRepository;
    private final CustomerRepository customerRepository;
    private final DemandRepository demandRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final AttachmentService attachmentService;
    private final Clock clock;

    public GroupDtos.Summary summary(GroupBuy group, AuthUser viewer) {
        GroupParticipation mine = viewer != null && viewer.isCustomer()
                ? participationRepository.findByGroupBuyIdAndCustomerId(group.getId(), viewer.customerId())
                .orElse(null) : null;
        java.math.BigDecimal total = participationRepository.sumActiveQuantity(group.getId());
        java.math.BigDecimal frozen = group.getFrozenTotalQty();
        boolean moqReached = group.getStatus() == GroupBuyStatus.RECRUITING
                ? total.compareTo(group.getMoq()) >= 0
                : (group.getMoqReached() != null ? group.getMoqReached()
                : frozen != null && frozen.compareTo(group.getMoq()) >= 0);
        boolean frozenMoqReached = frozen != null && frozen.compareTo(group.getMoq()) >= 0;
        String imageUrl = group.getImageAttachmentId() == null ? null
                : attachmentService.publicUrl(group.getImageAttachmentId());
        return new GroupDtos.Summary(
                group.getId(), group.getGroupNo(), group.getStatus().name(), group.getTitle(),
                group.getProductName(), group.getUnit(), group.getMoq(), total,
                frozen, group.getFrozenParticipantCount(), frozenMoqReached, moqReached,
                group.getDeadlineAt(), group.getDeadlineTimezone(), group.getPriceAmount(),
                group.getCurrency(), imageUrl,
                mine == null ? null : remainingQuantity(mine),
                mine == null ? null : mine.getStatus().name(),
                group.isProcurementPaused(), group.getResult(), scope(group), shippingFee(group));
    }

    public GroupDtos.Detail detail(GroupBuy group, AuthUser viewer) {
        GroupParticipation mine = viewer != null && viewer.isCustomer()
                ? participationRepository.findByGroupBuyIdAndCustomerId(group.getId(), viewer.customerId())
                .orElse(null) : null;
        java.math.BigDecimal total = participationRepository.sumActiveQuantity(group.getId());
        long participantCount = participationRepository
                .countByGroupBuyIdAndStatus(group.getId(), ParticipationStatus.ACTIVE);
        List<GroupDtos.ParticipantView> participants = viewer != null && viewer.isStaff()
                ? participants(group.getId()) : null;
        boolean moqReached = total.compareTo(group.getMoq()) >= 0;
        String imageUrl = group.getImageAttachmentId() == null ? null
                : attachmentService.publicUrl(group.getImageAttachmentId());
        boolean frozenMoqReached = group.getFrozenTotalQty() != null
                && group.getFrozenTotalQty().compareTo(group.getMoq()) >= 0;

        return new GroupDtos.Detail(
                group.getId(), group.getGroupNo(), group.getStatus().name(), group.getTitle(),
                group.getSkuCode(), group.getProductName(), group.getSpec(), imageUrl, group.getUnit(),
                group.getStepQty(), group.getMoq(), group.getMinParticipantQty(), group.getPriceAmount(),
                group.getCurrency(), group.getPriceTerms(), group.getDestinationCountry(),
                group.getDestinationDetail(), group.getDeadlineAt(), group.getDeadlineTimezone(),
                group.getExitRule(), group.getFailureRule(), group.getServiceTerms(), group.getTermsVersion(),
                group.getPublishedAt(), group.getClosedAt(), total, moqReached, (int) participantCount,
                group.getFrozenTotalQty(), group.getFrozenParticipantCount(), frozenMoqReached,
                group.getCurrentEffectiveQty() == null ? total : group.getCurrentEffectiveQty(),
                group.isProcurementPaused(), group.getPauseReason(), group.getResult(), group.getResultReason(),
                mine == null ? null : remainingQuantity(mine), mine == null ? null : mine.getStatus().name(),
                mine == null ? null : mine.getId(),
                mine == null || mine.getRowVersion() == null ? null : mine.getRowVersion().intValue(),
                mine == null ? null : mine.getDemandId(),
                participants, allowedActions(group, mine, viewer), scope(group), shippingFee(group));
    }

    private String scope(GroupBuy group) {
        return (group.getScope() == null ? GroupScope.OVERSEAS : group.getScope()).name();
    }

    private java.math.BigDecimal shippingFee(GroupBuy group) {
        if ((group.getScope() == null ? GroupScope.OVERSEAS : group.getScope()) == GroupScope.DOMESTIC) {
            return java.math.BigDecimal.ZERO;
        }
        return group.getShippingFee() == null ? java.math.BigDecimal.ZERO : group.getShippingFee();
    }

    private List<GroupDtos.ParticipantView> participants(Long groupId) {
        List<GroupDtos.ParticipantView> views = new ArrayList<>();
        for (GroupParticipation participation : participationRepository
                .findByGroupBuyIdOrderByIdAsc(groupId)) {
            Customer customer = customerRepository.findById(participation.getCustomerId()).orElse(null);
            Demand demand = demandRepository.findById(participation.getDemandId()).orElse(null);
            views.add(new GroupDtos.ParticipantView(participation.getId(), participation.getCustomerId(),
                    customer == null ? null : customer.getName(),
                    customer == null ? null : customer.getCode(),
                    participation.getDemandId(), demand == null ? null : demand.getDemandNo(),
                    remainingQuantity(participation), participation.getStatus().name(),
                    participation.getTermsVersion(), participation.getJoinedAt(), participation.getUpdatedAt()));
        }
        return views;
    }

    private java.math.BigDecimal remainingQuantity(GroupParticipation participation) {
        java.math.BigDecimal withdrawn = participation.getWithdrawnQty() == null
                ? java.math.BigDecimal.ZERO : participation.getWithdrawnQty();
        return participation.getQuantity().subtract(withdrawn).max(java.math.BigDecimal.ZERO);
    }

    private List<String> allowedActions(GroupBuy group, GroupParticipation mine, AuthUser viewer) {
        List<String> actions = new ArrayList<>();
        boolean beforeDeadline = clock.instant().isBefore(group.getDeadlineAt());
        boolean recruiting = group.getStatus() == GroupBuyStatus.RECRUITING;
        if (viewer != null && viewer.isCustomer()) {
            if (recruiting && beforeDeadline) {
                if (mine == null || mine.getStatus() != ParticipationStatus.ACTIVE) {
                    actions.add("JOIN");
                } else {
                    actions.add("UPDATE_QUANTITY");
                    actions.add("WITHDRAW");
                }
            }
            if (mine != null) {
                FollowUpOrder followUp = followUpOrderRepository
                        .findBySourceTypeAndSourceId(FollowUpSource.GROUP, mine.getId()).orElse(null);
                if (followUp != null) {
                    actions.add("VIEW_FOLLOW_UP");
                }
                if (!beforeDeadline || !recruiting) {
                    actions.add("REQUEST_CHANGE");
                }
            }
        }
        if (viewer != null && viewer.isStaff()) {
            if (group.getStatus() == GroupBuyStatus.DRAFT) {
                actions.add("EDIT");
                actions.add("PUBLISH");
            }
            if (group.getStatus() == GroupBuyStatus.RECRUITING) {
                actions.add("CANCEL");
            }
            if (group.getStatus() == GroupBuyStatus.CLOSED_PENDING_VERIFICATION) {
                actions.add("SET_RESULT");
            }
            if (group.getStatus() == GroupBuyStatus.FORMED
                    || group.getStatus() == GroupBuyStatus.CLOSED_PENDING_VERIFICATION) {
                actions.add("APPROVE_WITHDRAWAL");
            }
            if (group.getResult() != null && GroupResult.FORMED.name().equals(group.getResult())) {
                actions.add("VIEW_FOLLOW_UPS");
            }
        }
        return actions;
    }
}
