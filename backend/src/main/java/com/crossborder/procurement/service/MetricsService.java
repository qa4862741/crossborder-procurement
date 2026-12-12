package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.FollowUpOrder;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.enums.FollowUpStage;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.FollowUpOrderRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.QuoteAcceptanceRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.web.dto.OpsDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MetricsService {

    private final DemandRepository demandRepository;
    private final DemandVersionRepository demandVersionRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteAcceptanceRepository acceptanceRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final FollowUpOrderRepository followUpOrderRepository;

    @Transactional(readOnly = true)
    public OpsDtos.MetricsView metrics() {
        List<Demand> demands = demandRepository.findAll();
        Set<Long> quotableDemandIds = new HashSet<>();
        for (Demand demand : demands) {
            DemandVersion version = demandVersionRepository
                    .findFirstByDemandIdOrderByVersionNoDesc(demand.getId()).orElse(null);
            if (isQuotable(version)) {
                quotableDemandIds.add(demand.getId());
            }
        }
        Set<Long> quotedDemandIds = new HashSet<>();
        quoteRepository.findAll().forEach(quote -> {
            if (quote.getStatus() == QuoteStatus.SENT || quote.getStatus() == QuoteStatus.ACCEPTED
                    || quote.getStatus() == QuoteStatus.WITHDRAWN || quote.getStatus() == QuoteStatus.SUPERSEDED
                    || quote.getStatus() == QuoteStatus.EXPIRED) {
                quotedDemandIds.add(quote.getDemandId());
            }
        });
        long accepted = acceptanceRepository.count();

        List<GroupBuy> groups = groupBuyRepository.findAll();
        long closedGroups = groups.stream()
                .filter(group -> group.getStatus() == GroupBuyStatus.FORMED
                        || group.getStatus() == GroupBuyStatus.FAILED)
                .count();
        long moqReached = groups.stream()
                .filter(group -> (group.getStatus() == GroupBuyStatus.FORMED
                        || group.getStatus() == GroupBuyStatus.FAILED)
                        && Boolean.TRUE.equals(group.getMoqReached()))
                .count();
        long formed = groups.stream().filter(group -> group.getStatus() == GroupBuyStatus.FORMED).count();

        List<FollowUpOrder> orders = followUpOrderRepository.findAll();
        long procured = orders.stream().filter(this::hasProcurement).count();

        long total = demands.size();
        long quotable = quotableDemandIds.size();
        long quoted = quotedDemandIds.size();

        List<OpsDtos.MetricItem> items = new ArrayList<>();
        items.add(item("validDemandRate", "有效需求率", quotable, total));
        items.add(item("quoteCompletionRate", "报价完成率", quoted, quotable));
        items.add(item("acceptanceRate", "方案接受率", accepted, quoted));
        items.add(item("groupMoqRate", "拼单达标率", moqReached, closedGroups));
        items.add(item("groupFormationRate", "拼单成团率", formed, closedGroups));
        items.add(item("procurementConversion", "实际采购转化", procured, orders.size()));

        return new OpsDtos.MetricsView(total, quotable, quoted, accepted, closedGroups, moqReached,
                formed, orders.size(), procured, items);
    }

    private boolean hasProcurement(FollowUpOrder order) {
        if (order.isProcurementReleased()) {
            return true;
        }
        return order.getStage() == FollowUpStage.PROCUREMENT || order.getStage() == FollowUpStage.QC
                || order.getStage() == FollowUpStage.SHIPPING || order.getStage() == FollowUpStage.DELIVERED
                || order.getStage() == FollowUpStage.CLOSED;
    }

    private OpsDtos.MetricItem item(String key, String label, long numerator, long denominator) {
        Double rate = denominator == 0 ? null
                : BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP).doubleValue();
        return new OpsDtos.MetricItem(key, label, numerator, denominator, rate);
    }

    private boolean isQuotable(DemandVersion version) {
        return version != null
                && version.getSpec() != null && !version.getSpec().isBlank()
                && version.getQuantity() != null && version.getQuantity().compareTo(BigDecimal.ZERO) > 0
                && version.getUnit() != null && !version.getUnit().isBlank()
                && version.getDestinationCountry() != null && !version.getDestinationCountry().isBlank();
    }
}
