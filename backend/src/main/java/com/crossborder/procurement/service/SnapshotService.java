package com.crossborder.procurement.service;

import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.QuoteVersion;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds immutable JSON snapshots stored on confirmations and follow-up orders.
 * Later edits of master data must never change these values.
 */
@Service
@RequiredArgsConstructor
public class SnapshotService {

    private final ObjectMapper objectMapper;

    public String quoteSnapshot(Demand demand, DemandVersion demandVersion, Customer customer,
                                QuoteVersion quoteVersion) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("source", "QUOTE");
        snapshot.put("demandNo", demand.getDemandNo());
        snapshot.put("customerCode", customer.getCode());
        snapshot.put("customerName", customer.getName());
        snapshot.put("productName", quoteVersion.getProductName());
        snapshot.put("spec", quoteVersion.getSpec());
        snapshot.put("quantity", quoteVersion.getQuantity());
        snapshot.put("unit", quoteVersion.getUnit());
        snapshot.put("unitPrice", quoteVersion.getUnitPrice());
        snapshot.put("totalAmount", quoteVersion.getTotalAmount());
        snapshot.put("currency", quoteVersion.getCurrency());
        snapshot.put("destination", quoteVersion.getDestination());
        snapshot.put("validUntil", quoteVersion.getValidUntil());
        snapshot.put("validTimezone", quoteVersion.getValidTimezone());
        snapshot.put("deliveryTerms", quoteVersion.getDeliveryTerms());
        snapshot.put("termsText", quoteVersion.getTermsText());
        snapshot.put("demandVersionNo", demandVersion.getVersionNo());
        return write(snapshot);
    }

    public String groupSnapshot(GroupBuy group, GroupParticipation participation, Demand demand,
                                DemandVersion demandVersion, Customer customer) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("source", "GROUP");
        snapshot.put("groupNo", group.getGroupNo());
        snapshot.put("groupTermsVersion", group.getTermsVersion());
        snapshot.put("demandNo", demand.getDemandNo());
        snapshot.put("customerCode", customer.getCode());
        snapshot.put("customerName", customer.getName());
        snapshot.put("productName", group.getProductName());
        snapshot.put("spec", group.getSpec());
        BigDecimal withdrawn = participation.getWithdrawnQty() == null
                ? BigDecimal.ZERO : participation.getWithdrawnQty();
        snapshot.put("quantity", participation.getQuantity().subtract(withdrawn));
        snapshot.put("unit", group.getUnit());
        snapshot.put("priceAmount", group.getPriceAmount());
        snapshot.put("currency", group.getCurrency());
        snapshot.put("priceTerms", group.getPriceTerms());
        snapshot.put("moq", group.getMoq());
        snapshot.put("scope", group.getScope() == null ? "OVERSEAS" : group.getScope().name());
        snapshot.put("shippingFee", group.getShippingFee() == null ? BigDecimal.ZERO : group.getShippingFee());
        snapshot.put("destination", group.getDestinationDetail() == null
                || group.getDestinationDetail().isBlank()
                ? group.getDestinationCountry()
                : group.getDestinationCountry() + " " + group.getDestinationDetail());
        snapshot.put("deadlineAt", group.getDeadlineAt());
        snapshot.put("deadlineTimezone", group.getDeadlineTimezone());
        snapshot.put("serviceTerms", group.getServiceTerms());
        snapshot.put("demandVersionNo", demandVersion.getVersionNo());
        snapshot.put("joinedAt", participation.getJoinedAt());
        return write(snapshot);
    }

    public Map<String, Object> read(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (Exception ex) {
            return Map.of();
        }
    }

    public String text(Map<String, Object> snapshot, String key) {
        Object value = snapshot.get(key);
        return value == null ? null : String.valueOf(value);
    }

    public BigDecimal decimal(Map<String, Object> snapshot, String key) {
        Object value = snapshot.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String write(Map<String, Object> snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (Exception ex) {
            throw new IllegalStateException("无法生成业务快照", ex);
        }
    }
}
