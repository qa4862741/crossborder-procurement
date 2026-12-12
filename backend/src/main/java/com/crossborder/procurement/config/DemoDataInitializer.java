package com.crossborder.procurement.config;

import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.Demand;
import com.crossborder.procurement.domain.DemandVersion;
import com.crossborder.procurement.domain.ExceptionCase;
import com.crossborder.procurement.domain.GroupBuy;
import com.crossborder.procurement.domain.GroupParticipation;
import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.domain.Notification;
import com.crossborder.procurement.domain.Product;
import com.crossborder.procurement.domain.Quote;
import com.crossborder.procurement.domain.QuoteFee;
import com.crossborder.procurement.domain.QuoteVersion;
import com.crossborder.procurement.domain.SourcingRecord;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.CustomerSegment;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import com.crossborder.procurement.domain.enums.DemandSource;
import com.crossborder.procurement.domain.enums.DemandStatus;
import com.crossborder.procurement.domain.enums.ExceptionStatus;
import com.crossborder.procurement.domain.enums.ExceptionType;
import com.crossborder.procurement.domain.enums.FeeInclusion;
import com.crossborder.procurement.domain.enums.GroupBuyStatus;
import com.crossborder.procurement.domain.enums.NotificationStatus;
import com.crossborder.procurement.domain.enums.NotificationType;
import com.crossborder.procurement.domain.enums.ParticipationStatus;
import com.crossborder.procurement.domain.enums.ProductStatus;
import com.crossborder.procurement.domain.enums.QuoteStatus;
import com.crossborder.procurement.domain.enums.QuoteType;
import com.crossborder.procurement.domain.enums.QuoteVersionStatus;
import com.crossborder.procurement.domain.enums.UserRole;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.DemandRepository;
import com.crossborder.procurement.repo.DemandVersionRepository;
import com.crossborder.procurement.repo.ExceptionCaseRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.GroupParticipationRepository;
import com.crossborder.procurement.repo.NotificationRepository;
import com.crossborder.procurement.repo.ProductRepository;
import com.crossborder.procurement.repo.QuoteFeeRepository;
import com.crossborder.procurement.repo.QuoteRepository;
import com.crossborder.procurement.repo.QuoteVersionRepository;
import com.crossborder.procurement.repo.SourcingRecordRepository;
import com.crossborder.procurement.service.AttachmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Demo data for local review and UI screenshots. Enabled only by app.demo.enabled
 * (the h2 profile enables it). Never runs against a populated database.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.demo", name = "enabled", havingValue = "true")
public class DemoDataInitializer implements CommandLineRunner {

    private final CustomerRepository customerRepository;
    private final AppUserRepository userRepository;
    private final DemandRepository demandRepository;
    private final DemandVersionRepository demandVersionRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteVersionRepository quoteVersionRepository;
    private final QuoteFeeRepository feeRepository;
    private final GroupBuyRepository groupBuyRepository;
    private final GroupParticipationRepository participationRepository;
    private final SourcingRecordRepository sourcingRepository;
    private final ExceptionCaseRepository exceptionRepository;
    private final NotificationRepository notificationRepository;
    private final ProductRepository productRepository;
    private final AttachmentService attachmentService;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Demo data skipped, users already exist");
            return;
        }
        Customer anadolu = customer("TR-ANADOLU", "Anadolu Elektronik", "Hedi", "+90 555 010 2030",
                CustomerSegment.MID_SELLER);
        Customer bosphorus = customer("TR-BOSPHORUS", "Bosphorus Mobile", "Mert", "+90 555 010 7788",
                CustomerSegment.SMALL_B);

        user("admin", "admin123", "平台管理员", UserRole.ADMIN, null);
        user("operator", "operator123", "采购运营 Selin", UserRole.OPERATOR, null);
        AppUser customer1 = user("customer1", "customer123", "Anadolu 采购负责人", UserRole.CUSTOMER, anadolu.getId());
        AppUser customer2 = user("customer2", "customer123", "Bosphorus 采购负责人", UserRole.CUSTOMER, bosphorus.getId());

        Demand demandA = demand(anadolu, "DM-DEMO-0001", DemandStatus.QUOTED, DemandSource.DIRECT,
                "Anker 737 移动电源 24000mAh", "Anker 737 Power Bank",
                "型号 A1289，24000mAh，65W 双向快充，黑色", new BigDecimal("20"), "台",
                "TR", "Istanbul", "Beylikduzu 仓库");
        sourcing(demandA, "ANK-737", "Anker 737 移动电源 24000mAh",
                "型号 A1289，24000mAh，65W，黑色", "台", new BigDecimal("26.80"), "USD",
                new BigDecimal("100"), "已核实可采购，交期约 12 天");

        Quote quote = quote(demandA, "QT-DEMO-0001", QuoteStatus.SENT);
        QuoteVersion version = quoteVersion(quote, demandVersionRepository
                        .findFirstByDemandIdOrderByVersionNoDesc(demandA.getId()).orElseThrow(),
                QuoteType.FORMAL, "Anker 737 移动电源 24000mAh",
                "型号 A1289，24000mAh，65W 双向快充，黑色", new BigDecimal("20"), "台",
                new BigDecimal("38.50"), new BigDecimal("120.00"), BigDecimal.ZERO,
                new BigDecimal("40.00"), BigDecimal.ZERO, "USD", new BigDecimal("10"),
                true, false, "土耳其 Istanbul / Beylikduzu 仓库",
                Instant.now().plus(7, ChronoUnit.DAYS));
        version.setStatus(QuoteVersionStatus.SENT);
        version.setPublishedAt(Instant.now().minus(2, ChronoUnit.HOURS));
        quoteVersionRepository.save(version);
        quote.setCurrentVersionNo(1);
        quote.setCurrentVersionId(version.getId());
        quoteRepository.save(quote);
        fee(version, "头程/尾程运费", new BigDecimal("120.00"), FeeInclusion.INCLUDED, "客户", "含土耳其清关后派送");
        fee(version, "进口税费", BigDecimal.ZERO, FeeInclusion.NOT_APPLICABLE, "客户", "按 D05 待确认");

        GroupBuy group1 = group("GRP-DEMO-0001", "Anker 737 移动电源拼单",
                "Anker 737 移动电源 24000mAh", "型号 A1289，24000mAh，65W，黑色", new BigDecimal("20"),
                new BigDecimal("100"), new BigDecimal("20"), new BigDecimal("36.00"), "USD",
                Instant.now().plus(7, ChronoUnit.DAYS), GroupBuyStatus.RECRUITING);
        Demand demandB = demand(bosphorus, "DM-DEMO-0002", DemandStatus.GROUP_INTENT, DemandSource.GROUP,
                "Anker 737 移动电源 24000mAh", "Anker 737 Power Bank",
                "型号 A1289，24000mAh，65W，黑色", new BigDecimal("40"), "台",
                "TR", "Istanbul", "Bosphorus 门店");
        participation(group1, demandB, customer2, new BigDecimal("40"), ParticipationStatus.ACTIVE);

        GroupBuy group2 = group("GRP-DEMO-0002", "Baseus 65W 氮化镓充电器拼单",
                "Baseus 65W GaN 充电器", "双 C 口，欧规插头", new BigDecimal("20"),
                new BigDecimal("100"), new BigDecimal("20"), new BigDecimal("11.20"), "USD",
                Instant.now().minus(1, ChronoUnit.HOURS), GroupBuyStatus.CLOSED_PENDING_VERIFICATION);
        group2.setFrozenTotalQty(new BigDecimal("100"));
        group2.setFrozenParticipantCount(1);
        group2.setMoqReached(true);
        group2.setCurrentEffectiveQty(new BigDecimal("100"));
        group2.setClosedAt(Instant.now().minus(1, ChronoUnit.HOURS));
        groupBuyRepository.save(group2);
        Demand demandC = demand(anadolu, "DM-DEMO-0003", DemandStatus.GROUP_INTENT, DemandSource.GROUP,
                "Baseus 65W GaN 充电器", "Baseus GaN charger",
                "双 C 口，欧规插头", new BigDecimal("100"), "台",
                "TR", "Istanbul", "Anadolu 仓库");
        participation(group2, demandC, customer1, new BigDecimal("100"), ParticipationStatus.ACTIVE);

        ExceptionCase exception = new ExceptionCase();
        exception.setCaseNo("EX-DEMO-0001");
        exception.setCustomerId(anadolu.getId());
        exception.setDemandId(demandA.getId());
        exception.setType(ExceptionType.LOGISTICS_DELAY);
        exception.setDescription("客户询问上一批货的土耳其清关进度，需要运营给出说明。");
        exception.setStatus(ExceptionStatus.OPEN);
        exception.setOwnerName("采购运营 Selin");
        exceptionRepository.save(exception);

        notification(customer1.getId(), NotificationType.QUOTE_ISSUED, "收到新的正式报价 QT-DEMO-0001",
                "Anker 737 移动电源，20 台，总额 USD 930.00，有效期 7 天。", "QUOTE", quote.getId(), "/quotes/" + quote.getId());
        notification(customer1.getId(), NotificationType.EXCEPTION_UPDATED, "异常处理中 EX-DEMO-0001",
                "运营正在核实清关进度。", "EXCEPTION", exception.getId(), "/exceptions/" + exception.getId());
        notification(customer2.getId(), NotificationType.GROUP_PUBLISHED, "拼单招募中 GRP-DEMO-0001",
                "Anker 737 拼单已参与 40 台，目标 100 台。", "GROUP_BUY", group1.getId(), "/group-buys/" + group1.getId());

        product("PR-DEMO-0001", "Anker 737 移动电源 24000mAh",
                "24000mAh · 65W 双向快充 · 黑色", "充电与电源", "Anker", "ANK-737",
                "型号 A1289，24000mAh，65W 双向快充，黑色", "台", new BigDecimal("20"),
                new BigDecimal("38.50"), "USD", ProductStatus.PUBLISHED, "/demo/product-1.png");
        product("PR-DEMO-0002", "Baseus 65W 氮化镓充电器",
                "双 C 口 · 欧规插头 · 白色", "充电器", "Baseus", "BS-65W",
                "双 C 口，65W，欧规插头", "台", new BigDecimal("20"),
                new BigDecimal("11.20"), "USD", ProductStatus.PUBLISHED, "/demo/product-2.png");
        product("PR-DEMO-0003", "UGREEN USB-C 100W 数据线 2m",
                "100W 快充 · 编织线 · 2 米", "线材", "UGREEN", "UG-100W",
                "USB-C to USB-C，100W，2m 编织线", "条", new BigDecimal("50"),
                new BigDecimal("3.80"), "USD", ProductStatus.PUBLISHED, "/demo/product-3.png");
        product("PR-DEMO-0004", "Anker 737 收纳包",
                "适配 737 移动电源", "配件", "Anker", "ANK-737-CASE",
                "EVA 硬壳收纳包", "个", new BigDecimal("100"),
                new BigDecimal("1.60"), "USD", ProductStatus.DRAFT, null);

        log.info("Demo data initialized: admin/admin123, operator/operator123, customer1/customer123, customer2/customer123");
    }

    private Customer customer(String code, String name, String contact, String channel, CustomerSegment segment) {
        Customer customer = new Customer();
        customer.setCode(code);
        customer.setName(name);
        customer.setContactName(contact);
        customer.setContactChannel(channel);
        customer.setCountry("TR");
        customer.setSegment(segment);
        customer.setTimezone("Europe/Istanbul");
        customer.setStatus(CustomerStatus.ACTIVE);
        return customerRepository.save(customer);
    }

    private AppUser user(String username, String password, String displayName, UserRole role, Long customerId) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setCustomerId(customerId);
        user.setStatus(AccountStatus.ACTIVE);
        return userRepository.save(user);
    }

    private Demand demand(Customer customer, String no, DemandStatus status, DemandSource source,
                          String title, String description, String spec, BigDecimal quantity, String unit,
                          String country, String city, String detail) {
        Demand demand = new Demand();
        demand.setDemandNo(no);
        demand.setCustomerId(customer.getId());
        demand.setStatus(status);
        demand.setSource(source);
        demand.setCurrentVersionNo(1);
        demand.setCreatedBy(customer.getId());
        demand = demandRepository.save(demand);

        DemandVersion version = new DemandVersion();
        version.setDemandId(demand.getId());
        version.setVersionNo(1);
        version.setTitle(title);
        version.setDescription(description);
        version.setSpec(spec);
        version.setQuantity(quantity);
        version.setUnit(unit);
        version.setDestinationCountry(country);
        version.setDestinationCity(city);
        version.setDestinationDetail(detail);
        version.setCreatedBy(customer.getId());
        demandVersionRepository.save(version);
        return demand;
    }

    private void sourcing(Demand demand, String sku, String name, String spec, String unit,
                          BigDecimal cost, String currency, BigDecimal moq, String status) {
        SourcingRecord record = new SourcingRecord();
        record.setDemandId(demand.getId());
        record.setSkuCode(sku);
        record.setProductName(name);
        record.setSpec(spec);
        record.setUnit(unit);
        record.setSupplierRef("SUP-SZ-018");
        record.setCostAmount(cost);
        record.setCostCurrency(currency);
        record.setMoq(moq);
        record.setSupplyStatus(status);
        record.setVerifiedAt(Instant.now().minus(1, ChronoUnit.DAYS));
        record.setNote("内部成本，禁止对客展示");
        record.setCreatedBy(2L);
        sourcingRepository.save(record);
    }

    private Quote quote(Demand demand, String no, QuoteStatus status) {
        Quote quote = new Quote();
        quote.setQuoteNo(no);
        quote.setDemandId(demand.getId());
        quote.setStatus(status);
        return quoteRepository.save(quote);
    }

    private QuoteVersion quoteVersion(Quote quote, DemandVersion demandVersion, QuoteType type,
                                      String name, String spec, BigDecimal quantity, String unit,
                                      BigDecimal unitPrice, BigDecimal shipping, BigDecimal tax,
                                      BigDecimal service, BigDecimal discount, String currency,
                                      BigDecimal customerMoq, boolean verified, boolean unknownCost,
                                      String destination, Instant validUntil) {
        QuoteVersion version = new QuoteVersion();
        version.setQuoteId(quote.getId());
        version.setVersionNo(1);
        version.setDemandVersionId(demandVersion.getId());
        version.setQuoteType(type);
        version.setProductName(name);
        version.setSpec(spec);
        version.setQuantity(quantity);
        version.setUnit(unit);
        BigDecimal subtotal = unitPrice.multiply(quantity).setScale(2, java.math.RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(shipping).add(tax).add(service).subtract(discount);
        version.setUnitPrice(unitPrice);
        version.setSubtotal(subtotal);
        version.setShippingFee(shipping);
        version.setTaxFee(tax);
        version.setServiceFee(service);
        version.setDiscount(discount);
        version.setTotalAmount(total);
        version.setCurrency(currency);
        version.setCustomerMoq(customerMoq);
        version.setFeesVerified(verified);
        version.setHasUnknownCost(unknownCost);
        version.setDestination(destination);
        version.setDeliveryTerms("品控后发运，预计 12-18 天到达伊斯坦布尔；估计时效不构成保证。");
        version.setLeadTimeDays(18);
        version.setValidUntil(validUntil);
        version.setValidTimezone("Europe/Istanbul");
        version.setTermsText("本报价为采购意向确认，不代表已付款、已锁货或已向供应商下单。");
        version.setStatus(QuoteVersionStatus.DRAFT);
        version.setCreatedBy(2L);
        return quoteVersionRepository.save(version);
    }

    private void fee(QuoteVersion version, String name, BigDecimal amount, FeeInclusion inclusion,
                     String payer, String note) {
        QuoteFee fee = new QuoteFee();
        fee.setQuoteVersionId(version.getId());
        fee.setName(name);
        fee.setAmount(amount);
        fee.setInclusion(inclusion);
        fee.setPayer(payer);
        fee.setNote(note);
        fee.setSortOrder(0);
        feeRepository.save(fee);
    }

    private GroupBuy group(String no, String title, String product, String spec, BigDecimal step,
                           BigDecimal moq, BigDecimal min, BigDecimal price, String currency,
                           Instant deadline, GroupBuyStatus status) {
        GroupBuy group = new GroupBuy();
        group.setGroupNo(no);
        group.setTitle(title);
        group.setStatus(status);
        group.setSkuCode("ANK-737");
        group.setProductName(product);
        group.setSpec(spec);
        group.setUnit("台");
        group.setStepQty(step);
        group.setMoq(moq);
        group.setMinParticipantQty(min);
        group.setPriceAmount(price);
        group.setCurrency(currency);
        group.setPriceTerms("达到团 MOQ 后的单价，含品控与土耳其派送；不含进口税费，税费按 D05 另行确认。");
        group.setDestinationCountry("TR");
        group.setDestinationDetail("Istanbul 市区仓库");
        group.setDeadlineAt(deadline);
        group.setDeadlineTimezone("Europe/Istanbul");
        group.setExitRule("招募截止前可退出；截止后只能提交变更或取消申请。");
        group.setFailureRule("未达 MOQ 或货源不可用则不成团，不生成采购单，不显示退款成功。");
        group.setServiceTerms("运营人工核实采购条件；成团不代表已付款或已锁货。");
        group.setTermsVersion(1);
        group.setCreatedBy(2L);
        if (status != GroupBuyStatus.DRAFT) {
            group.setPublishedAt(Instant.now().minus(2, ChronoUnit.DAYS));
        }
        return groupBuyRepository.save(group);
    }

    private void participation(GroupBuy group, Demand demand, AppUser user, BigDecimal quantity,
                               ParticipationStatus status) {
        GroupParticipation participation = new GroupParticipation();
        participation.setGroupBuyId(group.getId());
        participation.setCustomerId(user.getCustomerId());
        participation.setDemandId(demand.getId());
        participation.setDemandVersionId(demandVersionRepository
                .findFirstByDemandIdOrderByVersionNoDesc(demand.getId()).orElseThrow().getId());
        participation.setQuantity(quantity);
        participation.setTermsVersion(group.getTermsVersion());
        participation.setStatus(status);
        participation.setJoinedAt(Instant.now().minus(1, ChronoUnit.DAYS));
        participationRepository.save(participation);
    }

    private void product(String no, String name, String subtitle, String category, String brand,
                         String sku, String spec, String unit, BigDecimal moq, BigDecimal price,
                         String currency, ProductStatus status, String imageResource) {
        Product product = new Product();
        product.setProductNo(no);
        product.setName(name);
        product.setSubtitle(subtitle);
        product.setDescription("演示商品资料，正式采购需由运营确认规格、MOQ 与交付条件。");
        product.setCategory(category);
        product.setBrand(brand);
        product.setSku(sku);
        product.setSpec(spec);
        product.setUnit(unit);
        product.setMoq(moq);
        product.setPriceAmount(price);
        product.setCurrency(currency);
        product.setPriceNote("参考价，正式报价以运营确认为准");
        product.setStatus(status);
        product.setPublishedAt(status == ProductStatus.PUBLISHED
                ? Instant.now().minus(1, ChronoUnit.DAYS) : null);
        product.setCreatedBy(2L);
        product = productRepository.save(product);
        if (imageResource != null) {
            try (InputStream input = getClass().getResourceAsStream(imageResource)) {
                if (input != null) {
                    Attachment attachment = attachmentService.storeDemoImage(
                            input.readAllBytes(), "demo-product.png", 2L, product.getId());
                    product.setImageAttachmentId(attachment.getId());
                    productRepository.save(product);
                }
            } catch (IOException ex) {
                throw new IllegalStateException("无法加载演示商品图片 " + imageResource, ex);
            }
        }
    }

    private void notification(Long userId, NotificationType type, String title, String body,
                               String bizType, Long bizId, String path) {
        Notification notification = new Notification();
        notification.setRecipientUserId(userId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setBody(body);
        notification.setBizType(bizType);
        notification.setBizId(bizId);
        notification.setActionPath(path);
        notification.setStatus(NotificationStatus.SENT);
        notification.setSentAt(Instant.now());
        notificationRepository.save(notification);
    }
}
