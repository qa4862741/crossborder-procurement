package com.crossborder.procurement.android.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Gson DTOs mirroring the backend contract. Nested static classes keep the
 * client model compact while preserving field names.
 */
public final class Models {

    private Models() {
    }

    public static class LoginRequest {
        public String username;
        public String password;

        public LoginRequest(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }

    public static class RegisterRequest {
        public String companyName;
        public String contactName;
        public String username;
        public String password;
        public String country;
        public String contactChannel;
        public String timezone;

        public RegisterRequest(String companyName, String contactName, String username,
                               String password, String country, String contactChannel,
                               String timezone) {
            this.companyName = companyName;
            this.contactName = contactName;
            this.username = username;
            this.password = password;
            this.country = country;
            this.contactChannel = contactChannel;
            this.timezone = timezone;
        }
    }

    public static class ProfileUpdate {
        public String nickname;
        public String country;
        public String companyName;
        public String username;

        public ProfileUpdate(String nickname, String country, String companyName, String username) {
            this.nickname = nickname;
            this.country = country;
            this.companyName = companyName;
            this.username = username;
        }
    }

    public static class LoginResponse {
        public String token;
        public String tokenType;
        public long expiresInSeconds;
        public User user;
        public Customer customer;
    }

    public static class User {
        public Long id;
        public String username;
        public String displayName;
        public String role;
        public Long customerId;
        public String status;
    }

    public static class Customer {
        public Long id;
        public String code;
        public String name;
        public String contactName;
        public String contactChannel;
        public String country;
        public String segment;
        public String timezone;
        public String status;
    }

    public static class Page<T> {
        public List<T> items;
        public int page;
        public int size;
        public long total;
        public int totalPages;
    }

    public static class Attachment {
        public Long id;
        public String fileName;
        public String contentType;
        public long sizeBytes;
        public String url;
    }

    public static class Product {
        public Long id;
        public String productNo;
        public String name;
        public String subtitle;
        public String description;
        public String category;
        public String brand;
        public String sku;
        public String spec;
        public String unit;
        public BigDecimal moq;
        public BigDecimal priceAmount;
        public String currency;
        public String priceNote;
        public Long imageAttachmentId;
        public String imageUrl;
        public String status;
        public String publishedAt;
        public String updatedAt;
    }

    public static class DemandSummary {
        public Long id;
        public String demandNo;
        public String status;
        public String title;
        public BigDecimal quantity;
        public String unit;
        public String destination;
        public Integer currentVersionNo;
        public String updatedAt;
        public String imageUrl;
        public Long quoteId;
        public String quoteStatus;
        public boolean needsInfo;
    }

    public static class DemandVersion {
        public Long id;
        public Integer versionNo;
        public String title;
        public String brand;
        public String description;
        public String spec;
        public BigDecimal quantity;
        public String unit;
        public String destinationCountry;
        public String destinationCity;
        public String destinationDetail;
        public String shippingMethod;
        public String createdAt;
    }

    public static class Message {
        public Long id;
        public String authorType;
        public String authorName;
        public String content;
        public boolean internalOnly;
        public String createdAt;
    }

    public static class DemandDetail {
        public Long id;
        public String demandNo;
        public String status;
        public String source;
        public String customerName;
        public Integer currentVersionNo;
        public String createdAt;
        public String updatedAt;
        public DemandVersion currentVersion;
        public List<DemandVersion> versions;
        public List<Message> messages;
        public List<Attachment> attachments;
        public QuoteDetail quote;
        public Long followUpId;
        public Long groupBuyId;
        public Long participationId;
        public String customerTimezone;
        public List<String> allowedActions;
    }

    public static class QuoteDetail {
        public Long id;
        public String quoteNo;
        public Long demandId;
        public String status;
        public Integer currentVersionNo;
        public QuoteVersion currentVersion;
        public List<QuoteVersion> history;
        public ShippingStandard shippingStandard;
    }

    public static class ShippingStandard {
        public Long id;
        public Long quoteId;
        public String note;
        public Long uploadedBy;
        public String uploadedByName;
        public String uploadedAt;
        public String updatedAt;
        public List<Attachment> attachments;
    }

    public static class QuoteVersion {
        public Long id;
        public Integer versionNo;
        public String quoteType;
        public String productName;
        public String spec;
        public Long imageAttachmentId;
        public String imageUrl;
        public BigDecimal quantity;
        public String unit;
        public BigDecimal unitPrice;
        public BigDecimal subtotal;
        public BigDecimal shippingFee;
        public BigDecimal taxFee;
        public BigDecimal serviceFee;
        public BigDecimal discount;
        public BigDecimal totalAmount;
        public String currency;
        public BigDecimal customerMoq;
        public boolean hasUnknownCost;
        public boolean feesVerified;
        public String destination;
        public String deliveryTerms;
        public Integer leadTimeDays;
        public String validUntil;
        public String validTimezone;
        public String termsText;
        public String status;
        public String withdrawReason;
        public String publishedAt;
        public List<Fee> fees;
    }

    public static class Fee {
        public Long id;
        public String name;
        public BigDecimal amount;
        public String inclusion;
        public String payer;
        public String note;
    }

    public static class GroupSummary {
        public Long id;
        public String groupNo;
        public String status;
        public String title;
        public String productName;
        public String unit;
        public BigDecimal moq;
        public BigDecimal totalQuantity;
        public BigDecimal frozenTotalQty;
        public Integer frozenParticipantCount;
        public Boolean frozenMoqReached;
        public boolean moqReached;
        public String deadlineAt;
        public String deadlineTimezone;
        public BigDecimal priceAmount;
        public String currency;
        public String imageUrl;
        public BigDecimal myQuantity;
        public String myStatus;
        public Boolean procurementPaused;
        public String result;
        public String scope;
        public BigDecimal shippingFee;
    }

    public static class GroupDetail {
        public Long id;
        public String groupNo;
        public String status;
        public String title;
        public String skuCode;
        public String productName;
        public String spec;
        public String imageUrl;
        public String unit;
        public BigDecimal stepQty;
        public BigDecimal moq;
        public BigDecimal minParticipantQty;
        public BigDecimal priceAmount;
        public String currency;
        public String priceTerms;
        public String destinationCountry;
        public String destinationDetail;
        public String deadlineAt;
        public String deadlineTimezone;
        public String exitRule;
        public String failureRule;
        public String serviceTerms;
        public Integer termsVersion;
        public String publishedAt;
        public String closedAt;
        public BigDecimal totalQuantity;
        public boolean moqReached;
        public Integer participantCount;
        public BigDecimal frozenTotalQty;
        public Integer frozenParticipantCount;
        public Boolean frozenMoqReached;
        public BigDecimal currentEffectiveQty;
        public Boolean procurementPaused;
        public String pauseReason;
        public String result;
        public String resultReason;
        public BigDecimal myQuantity;
        public String myStatus;
        public Long myParticipationId;
        public Integer myParticipationVersion;
        public Long myDemandId;
        public List<Participant> participants;
        public List<String> allowedActions;
        public String scope;
        public BigDecimal shippingFee;
    }

    public static class Participant {
        public Long id;
        public Long customerId;
        public String customerName;
        public String customerCode;
        public Long demandId;
        public String demandNo;
        public BigDecimal quantity;
        public String status;
        public Integer termsVersion;
        public String joinedAt;
        public String updatedAt;
    }

    public static class FollowUpSummary {
        public Long id;
        public String orderNo;
        public Long customerId;
        public String customerName;
        public Long demandId;
        public String demandNo;
        public String sourceType;
        public String stage;
        public String productName;
        public BigDecimal quantity;
        public String unit;
        public BigDecimal totalAmount;
        public String currency;
        public String updatedAt;
        public boolean qcBlocked;
        public boolean procurementBlocked;
    }

    public static class FollowUpDetail {
        public Long id;
        public String orderNo;
        public Long customerId;
        public String customerName;
        public Long demandId;
        public String demandNo;
        public String sourceType;
        public Long groupBuyId;
        public String groupNo;
        public String stage;
        public String productName;
        public String spec;
        public BigDecimal quantity;
        public String unit;
        public BigDecimal totalAmount;
        public String currency;
        public String snapshotJson;
        public boolean procurementPolicyOk;
        public boolean paymentVerified;
        public boolean goodsLocked;
        public boolean procurementReleased;
        public String qcResult;
        public String qcCheckedAt;
        public String qcNote;
        public String qcImageUrl;
        public String carrier;
        public String trackingNo;
        public String shippedAt;
        public String deliveryNote;
        public String deliveredAt;
        public String closedAt;
        public String cancelReason;
        public String createdAt;
        public String updatedAt;
        public List<FollowUpEvent> events;
        public List<ExceptionView> exceptions;
        public List<String> allowedActions;
        public String customerTimezone;
    }

    public static class FollowUpEvent {
        public Long id;
        public String action;
        public String fromStage;
        public String toStage;
        public String note;
        public String operatorName;
        public String createdAt;
    }

    public static class ExceptionView {
        public Long id;
        public String caseNo;
        public Long customerId;
        public String customerName;
        public Long demandId;
        public String demandNo;
        public Long followUpId;
        public Long groupBuyId;
        public String type;
        public String description;
        public String status;
        public String proposedSolution;
        public boolean solutionChangedTerms;
        public String customerFeedback;
        public String customerDecision;
        public String ownerName;
        public String resolution;
        public String resolvedAt;
        public String createdAt;
        public String updatedAt;
        public List<String> allowedActions;
    }

    public static class NotificationView {
        public Long id;
        public String type;
        public String title;
        public String body;
        public String bizType;
        public Long bizId;
        public String actionPath;
        public boolean read;
        public String createdAt;
    }

    public static class Acceptance {
        public Long id;
        public Long quoteId;
        public Integer versionNo;
        public String productName;
        public BigDecimal quantity;
        public String unit;
        public BigDecimal totalAmount;
        public String currency;
        public String acceptedAt;
        public Long followUpId;
        public String followUpStage;
    }

    public static class DemandCreate {
        public String title;
        public String brand;
        public String description;
        public String spec;
        public BigDecimal quantity;
        public String unit;
        public String destinationCountry;
        public String destinationCity;
        public String destinationDetail;
        public String shippingMethod;
        public List<Long> attachmentIds;
    }

    public static class DemandUpdate {
        public String title;
        public String brand;
        public String description;
        public String spec;
        public BigDecimal quantity;
        public String unit;
        public String destinationCountry;
        public String destinationCity;
        public String destinationDetail;
        public String shippingMethod;
        public List<Long> attachmentIds;
        public Integer expectedVersionNo;
    }

    public static class MessageRequest {
        public String content;

        public MessageRequest(String content) {
            this.content = content;
        }
    }

    public static class ReasonRequest {
        public String reason;

        public ReasonRequest(String reason) {
            this.reason = reason;
        }
    }

    public static class AcceptRequest {
        public Integer versionNo;
        public Integer expectedDemandVersionNo;

        public AcceptRequest(Integer versionNo, Integer expectedDemandVersionNo) {
            this.versionNo = versionNo;
            this.expectedDemandVersionNo = expectedDemandVersionNo;
        }
    }

    public static class AdjustmentRequest {
        public String note;

        public AdjustmentRequest(String note) {
            this.note = note;
        }
    }

    public static class JoinRequest {
        public BigDecimal quantity;
        public Long demandId;

        public JoinRequest(BigDecimal quantity, Long demandId) {
            this.quantity = quantity;
            this.demandId = demandId;
        }
    }

    public static class ParticipationUpdate {
        public BigDecimal quantity;
        public Integer expectedVersion;

        public ParticipationUpdate(BigDecimal quantity, Integer expectedVersion) {
            this.quantity = quantity;
            this.expectedVersion = expectedVersion;
        }
    }

    public static class ExceptionCreate {
        public String type;
        public String description;
        public Long demandId;
        public Long followUpId;
        public Long groupBuyId;
    }

    public static class FeedbackRequest {
        public String decision;
        public String feedback;
    }
}
