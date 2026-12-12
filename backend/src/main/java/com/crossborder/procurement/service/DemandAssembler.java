package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandMessage;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteAcceptance;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.domain.enums.AttachmentOwnerType;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.FollowUpSource;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import com.crossborder.procurement.repo.AttachmentRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandMessageRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.QuoteAcceptanceRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.web.dto.DemandDtos;
import com.crossborder.procurement.web.dto.QuoteDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DemandAssembler {

    private final DemandVersionRepository versionRepository;
    private final DemandMessageRepository messageRepository;
    private final AttachmentRepository attachmentRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteVersionRepository quoteVersionRepository;
    private final QuoteAcceptanceRepository acceptanceRepository;
    private final GroupParticipationRepository participationRepository;
    private final FollowUpOrderRepository followUpOrderRepository;
    private final CustomerRepository customerRepository;
    private final QuoteAssembler quoteAssembler;
    private final AttachmentService attachmentService;
    private final Clock clock;

    public DemandDtos.Summary summary(Demand demand) {
        DemandVersion version = versionRepository.findFirstByDemandIdOrderByVersionNoDesc(demand.getId())
                .orElse(null);
        Optional<Quote> quote = quoteRepository.findByDemandId(demand.getId());
        String imageUrl = attachmentRepository
                .findByOwnerTypeAndOwnerIdOrderByIdAsc(AttachmentOwnerType.DEMAND, demand.getId()).stream()
                .findFirst().map(attachment -> attachmentService.publicUrl(attachment.getId())).orElse(null);
        return new DemandDtos.Summary(
                demand.getId(), demand.getDemandNo(), demand.getStatus().name(),
                version == null ? null : version.getTitle(),
                version == null ? null : version.getQuantity(),
                version == null ? null : version.getUnit(),
                version == null ? null : destination(version),
                demand.getCurrentVersionNo(), demand.getUpdatedAt(), imageUrl,
                quote.map(Quote::getId).orElse(null),
                quote.map(item -> item.getStatus().name()).orElse(null),
                demand.getStatus() == DemandStatus.NEED_INFO);
    }

    public DemandDtos.Detail detail(Demand demand, AuthUser viewer) {
        boolean staff = viewer.isStaff();
        Customer customer = customerRepository.findById(demand.getCustomerId()).orElse(null);
        List<DemandVersion> versions = versionRepository.findByDemandIdOrderByVersionNoDesc(demand.getId());
        DemandVersion current = versions.stream()
                .filter(version -> version.getVersionNo().equals(demand.getCurrentVersionNo()))
                .findFirst().orElse(versions.isEmpty() ? null : versions.get(0));

        List<DemandDtos.MessageView> messages = messageRepository
                .findByDemandIdOrderByCreatedAtAsc(demand.getId()).stream()
                .filter(message -> staff || !message.isInternalOnly())
                .map(this::messageView)
                .toList();

        List<Attachment> attachments = attachmentRepository
                .findByOwnerTypeAndOwnerIdOrderByIdAsc(AttachmentOwnerType.DEMAND, demand.getId());
        List<DemandDtos.AttachmentView> attachmentViews = attachments.stream().map(this::attachmentView).toList();

        Quote quote = quoteRepository.findByDemandId(demand.getId()).orElse(null);
        QuoteDtos.Detail quoteDetail = quote == null ? null
                : quoteAssembler.detail(quote, staff || quote.getStatus() == QuoteStatus.ACCEPTED);

        Long followUpId = null;
        Long groupBuyId = null;
        Long participationId = null;
        Optional<QuoteAcceptance> acceptance = acceptanceRepository.findByDemandId(demand.getId());
        if (acceptance.isPresent()) {
            followUpId = acceptance.get().getFollowUpId();
        }
        List<GroupParticipation> participations = participationRepository
                .findByDemandIdOrderByIdDesc(demand.getId());
        if (!participations.isEmpty()) {
            GroupParticipation participation = participations.get(0);
            participationId = participation.getId();
            groupBuyId = participation.getGroupBuyId();
            FollowUpOrder groupFollowUp = followUpOrderRepository
                    .findBySourceTypeAndSourceId(FollowUpSource.GROUP, participation.getId()).orElse(null);
            if (groupFollowUp != null) {
                followUpId = groupFollowUp.getId();
            }
        }

        List<String> actions = allowedActions(demand, current, quote, quoteDetail, acceptance.isPresent(),
                participations, viewer);

        return new DemandDtos.Detail(
                demand.getId(), demand.getDemandNo(), demand.getStatus().name(), demand.getSource().name(),
                customer == null ? null : customer.getName(), demand.getCurrentVersionNo(),
                demand.getCreatedAt(), demand.getUpdatedAt(),
                current == null ? null : versionView(current),
                versions.stream().map(this::versionView).toList(),
                messages, attachmentViews, quoteDetail, followUpId, groupBuyId, participationId,
                customer == null ? null : customer.getTimezone(), actions);
    }

    private List<String> allowedActions(Demand demand, DemandVersion current, Quote quote,
                                        QuoteDtos.Detail quoteDetail, boolean accepted,
                                        List<GroupParticipation> participations, AuthUser viewer) {
        List<String> actions = new ArrayList<>();
        if (!viewer.isCustomer()) {
            return actions;
        }
        DemandStatus status = demand.getStatus();
        boolean terminal = status == DemandStatus.CANCELLED || status == DemandStatus.COMPLETED
                || status == DemandStatus.CLOSED_LOST;
        if (terminal) {
            return actions;
        }
        if (status != DemandStatus.INTENT_CONFIRMED && status != DemandStatus.FOLLOW_UP) {
            actions.add("SUPPLEMENT");
        }
        if (!accepted && (status == DemandStatus.SUBMITTED || status == DemandStatus.NEED_INFO
                || status == DemandStatus.PROCESSING || status == DemandStatus.QUOTED)) {
            actions.add("EDIT");
            boolean inGroup = participations.stream()
                    .anyMatch(p -> p.getStatus() == ParticipationStatus.ACTIVE);
            if (!inGroup) {
                actions.add("CANCEL");
            }
        }
        if (quoteDetail != null && quote != null && quote.getStatus() == QuoteStatus.SENT
                && quoteDetail.currentVersion() != null) {
            actions.add("VIEW_QUOTE");
            actions.add("REQUEST_ADJUSTMENT");
            actions.add("DECLINE_QUOTE");
            if (canAccept(demand, current, quoteDetail.currentVersion())) {
                actions.add("ACCEPT_QUOTE");
            }
        }
        if (accepted) {
            actions.add("REQUEST_CHANGE");
        }
        return actions;
    }

    public boolean canAccept(Demand demand, DemandVersion current, QuoteDtos.VersionView version) {
        if (current == null || version == null || version.id() == null) {
            return false;
        }
        if (!"FORMAL".equals(version.quoteType()) || !version.feesVerified() || version.hasUnknownCost()) {
            return false;
        }
        if (!QuoteVersionStatus.SENT.name().equals(version.status())) {
            return false;
        }
        if (version.validUntil() == null || !version.validUntil().isAfter(clock.instant())) {
            return false;
        }
        QuoteVersion quoteVersion = quoteVersionRepository.findById(version.id()).orElse(null);
        if (quoteVersion == null || !quoteVersion.getDemandVersionId().equals(current.getId())) {
            return false;
        }
        if (version.customerMoq() != null && version.quantity().compareTo(version.customerMoq()) < 0) {
            return false;
        }
        return demand.getStatus() == DemandStatus.QUOTED || demand.getStatus() == DemandStatus.PROCESSING
                || demand.getStatus() == DemandStatus.SUBMITTED || demand.getStatus() == DemandStatus.NEED_INFO;
    }

    public DemandDtos.VersionView versionView(DemandVersion version) {
        return new DemandDtos.VersionView(version.getId(), version.getVersionNo(), version.getTitle(),
                version.getBrand(), version.getDescription(), version.getSpec(), version.getQuantity(), version.getUnit(),
                version.getDestinationCountry(), version.getDestinationCity(), version.getDestinationDetail(),
                version.getShippingMethod(), version.getCreatedAt());
    }

    private DemandDtos.MessageView messageView(DemandMessage message) {
        return new DemandDtos.MessageView(message.getId(), message.getAuthorType().name(),
                message.getAuthorName(), message.getContent(), message.isInternalOnly(), message.getCreatedAt());
    }

    private DemandDtos.AttachmentView attachmentView(Attachment attachment) {
        return new DemandDtos.AttachmentView(attachment.getId(), attachment.getFileName(),
                attachment.getContentType(), attachment.getSizeBytes(),
                attachmentService.publicUrl(attachment.getId()));
    }

    private String destination(DemandVersion version) {
        if (version == null) {
            return null;
        }
        if (version.getDestinationCity() != null) {
            return version.getDestinationCountry() + " / " + version.getDestinationCity();
        }
        return version.getDestinationCountry();
    }
}
