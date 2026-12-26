package com.crossborder.procurement;

import com.crossborder.procurement.domain.AppUser;
import com.crossborder.procurement.domain.Customer;
import com.crossborder.procurement.domain.enums.AccountStatus;
import com.crossborder.procurement.domain.enums.CustomerSegment;
import com.crossborder.procurement.domain.enums.CustomerStatus;
import com.crossborder.procurement.domain.enums.UserRole;
import com.crossborder.procurement.repo.AppUserRepository;
import com.crossborder.procurement.repo.CustomerRepository;
import com.crossborder.procurement.repo.GroupBuyRepository;
import com.crossborder.procurement.repo.SystemSettingRepository;
import com.crossborder.procurement.service.GroupBuyService;
import com.crossborder.procurement.service.SettingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * End-to-end API flow suite shared by the H2 ({@link PlatformFlowTest}) and real
 * PostgreSQL ({@link PostgresPlatformFlowTest}, embedded Postgres, STORAGE_MODE=db)
 * runs so both profiles prove the same business behaviour.
 */
abstract class AbstractPlatformFlowTest {

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    protected CustomerRepository customerRepository;
    @Autowired
    protected AppUserRepository userRepository;
    @Autowired
    protected PasswordEncoder passwordEncoder;
    @Autowired
    protected SystemSettingRepository settingRepository;
    @Autowired
    protected GroupBuyRepository groupBuyRepository;
    @Autowired
    protected GroupBuyService groupBuyService;

    private Long customer1Id;
    private Long customer2Id;

    @BeforeEach
    void setUp() {
        // Only the postgres profile has attachment_blob; H2/MySQL file mode does not.
        deleteTableIfPresent("attachment_blob");
        for (String table : List.of("demand_message", "attachment", "sourcing_record", "quote_fee",
                "quote_acceptance", "follow_up_event", "follow_up_order", "group_participation",
                "group_buy", "quote_shipping_standard", "quote_version", "quote", "demand_version",
                "demand", "exception_case", "notification", "audit_log", "idempotency_record",
                "app_user", "customer", "biz_sequence", "product")) {
            jdbcTemplate.execute("DELETE FROM " + table);
        }
        Customer c1 = customer("TR-C1", "Customer One");
        Customer c2 = customer("TR-C2", "Customer Two");
        customer1Id = c1.getId();
        customer2Id = c2.getId();
        user("customer1", "customer123", UserRole.CUSTOMER, c1.getId());
        user("customer2", "customer123", UserRole.CUSTOMER, c2.getId());
        user("operator", "operator123", UserRole.OPERATOR, null);
        settingRepository.findById(SettingService.PROCUREMENT_POLICY_CONFIGURED).ifPresent(setting -> {
            setting.setValue("false");
            settingRepository.save(setting);
        });
    }

    @Test
    void ac01_customerCannotReadAnotherCustomersDemand() throws Exception {
        String token1 = login("customer1", "customer123");
        String token2 = login("customer2", "customer123");
        long demandId = createDemand(token1);

        mockMvc.perform(get("/api/customer/demands/" + demandId).header("Authorization", bearer(token2)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isEqualTo(404));
    }

    @Test
    void ac02_incompleteDemandCannotReceiveFormalQuote() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "Only a photo description");
        payload.put("description", "See attached photo");
        long demandId = id(postJson("/api/customer/demands", customer, payload, null));

        Map<String, Object> draft = quotePayload(new BigDecimal("20"), new BigDecimal("10"), true, false);
        long quoteId = id(postJson("/api/admin/demands/" + demandId + "/quotes", operator, draft, null));
        mockMvc.perform(post("/api/admin/quotes/" + quoteId + "/publish").header("Authorization", bearer(operator)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isEqualTo(422));
    }

    @Test
    void ac03_retryReturnsSameDemand() throws Exception {
        String token = login("customer1", "customer123");
        long first = id(postJson("/api/customer/demands", token, demandPayload(new BigDecimal("10")), "retry-1"));
        long second = id(postJson("/api/customer/demands", token, demandPayload(new BigDecimal("10")), "retry-1"));
        assertThat(second).isEqualTo(first);
        JsonNode page = json(apiGet("/api/customer/demands", token));
        assertThat(page.get("total").asLong()).isEqualTo(1);
    }

    @Test
    void ac04_demandChangeWithdrawsSentQuote() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));

        Map<String, Object> update = demandPayload(new BigDecimal("20"));
        update.put("expectedVersionNo", 1);
        json(apiPut("/api/customer/demands/" + demandId, customer, update));

        JsonNode quote = json(apiGet("/api/customer/quotes/" + quoteId, customer));
        assertThat(quote.get("status").asText()).isEqualTo("WITHDRAWN");

        Map<String, Object> accept = Map.of("versionNo", 1, "expectedDemandVersionNo", 1);
        mockMvc.perform(post("/api/customer/quotes/" + quoteId + "/accept")
                        .header("Authorization", bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(accept)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isEqualTo(409));
    }

    @Test
    void ac05_oldQuoteVersionCannotBeAccepted() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));

        Map<String, Object> second = quotePayload(new BigDecimal("10"), new BigDecimal("10"), true, false);
        second.put("unitPrice", new BigDecimal("42.00"));
        long draftId = id(postJson("/api/admin/demands/" + demandId + "/quotes", operator, second, null));
        json(apiPost("/api/admin/quotes/" + draftId + "/publish", operator, Map.of()));

        Map<String, Object> accept = Map.of("versionNo", 1, "expectedDemandVersionNo", 1);
        MvcResult result = mockMvc.perform(post("/api/customer/quotes/" + quoteId + "/accept")
                .header("Authorization", bearer(customer))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(accept))).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(result.getResponse().getContentAsString()).contains("QUOTE_SUPERSEDED");
    }

    @Test
    void ac07_acceptIsIdempotentAndCreatesOneFollowUp() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));
        Map<String, Object> accept = Map.of("versionNo", 1, "expectedDemandVersionNo", 1);

        JsonNode first = json(postJson("/api/customer/quotes/" + quoteId + "/accept", customer, accept, "accept-1"));
        JsonNode second = json(postJson("/api/customer/quotes/" + quoteId + "/accept", customer, accept, "accept-1"));
        assertThat(first.get("followUpId").asLong()).isEqualTo(second.get("followUpId").asLong());

        JsonNode followUps = json(apiGet("/api/customer/follow-ups", customer));
        assertThat(followUps.get("total").asLong()).isEqualTo(1);
    }

    @Test
    void ac09_groupTotalsFollowEffectiveQuantityAndStep() throws Exception {
        String customer1 = login("customer1", "customer123");
        String customer2 = login("customer2", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));

        long p1 = json(postJson("/api/customer/group-buys/" + groupId + "/participate", customer1,
                Map.of("quantity", 40), "g1")).get("myParticipationId").asLong();
        long p2 = json(postJson("/api/customer/group-buys/" + groupId + "/participate", customer2,
                Map.of("quantity", 60), "g2")).get("myParticipationId").asLong();
        JsonNode detail = json(apiGet("/api/customer/group-buys/" + groupId, customer1));
        assertThat(detail.get("totalQuantity").decimalValue()).isEqualByComparingTo("100");

        JsonNode p2Detail = json(apiGet("/api/customer/group-buys/" + groupId, customer2));
        JsonNode updated = json(apiPut("/api/customer/group-buys/" + groupId + "/participations/" + p2,
                customer2, Map.of("quantity", 20, "expectedVersion", p2Detail.get("myParticipationVersion").asInt())));
        assertThat(updated.get("totalQuantity").decimalValue()).isEqualByComparingTo("60");

        JsonNode p1Detail = json(apiGet("/api/customer/group-buys/" + groupId, customer1));
        mockMvc.perform(put("/api/customer/group-buys/" + groupId + "/participations/" + p1)
                        .header("Authorization", bearer(customer1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("quantity", 15,
                                "expectedVersion", p1Detail.get("myParticipationVersion").asInt()))))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isEqualTo(400));
    }

    @Test
    void ac10_duplicateJoinIsRejected() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));
        postJson("/api/customer/group-buys/" + groupId + "/participate", customer, Map.of("quantity", 40), "join-1");
        MvcResult second = postJson("/api/customer/group-buys/" + groupId + "/participate", customer,
                Map.of("quantity", 40), "join-2");
        assertThat(second.getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void ac11_deadlineRejectsMutationBeforeSchedulerRuns() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));
        postJson("/api/customer/group-buys/" + groupId + "/participate", customer, Map.of("quantity", 40), "deadline-1");

        var group = groupBuyRepository.findById(groupId).orElseThrow();
        group.setDeadlineAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        groupBuyRepository.save(group);

        MvcResult result = postJson("/api/customer/group-buys/" + groupId + "/participate", customer,
                Map.of("quantity", 20), "deadline-2");
        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        assertThat(result.getResponse().getContentAsString()).contains("GROUP_DEADLINE_REACHED");
    }

    @Test
    void ac12_moqReachedDoesNotCreateProcurement() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));
        postJson("/api/customer/group-buys/" + groupId + "/participate", customer, Map.of("quantity", 100), "moq-1");

        var group = groupBuyRepository.findById(groupId).orElseThrow();
        group.setDeadlineAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        groupBuyRepository.save(group);
        groupBuyService.closeIfDue(groupId);

        JsonNode adminDetail = json(apiGet("/api/admin/group-buys/" + groupId, operator));
        assertThat(adminDetail.get("status").asText()).isEqualTo("CLOSED_PENDING_VERIFICATION");
        assertThat(adminDetail.get("frozenMoqReached").asBoolean()).isTrue();

        JsonNode followUps = json(apiGet("/api/customer/follow-ups", customer));
        assertThat(followUps.get("total").asLong()).isZero();

        json(apiPost("/api/admin/group-buys/" + groupId + "/result", operator,
                Map.of("formed", true, "reason", "verified")));
        JsonNode after = json(apiGet("/api/customer/follow-ups", customer));
        assertThat(after.get("total").asLong()).isEqualTo(1);
    }

    @Test
    void ac19_formalQuoteRequiresVerifiedFees() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        Map<String, Object> draft = quotePayload(new BigDecimal("10"), new BigDecimal("10"), false, true);
        long quoteId = id(postJson("/api/admin/demands/" + demandId + "/quotes", operator, draft, null));
        MvcResult result = postJson("/api/admin/quotes/" + quoteId + "/publish", operator, Map.of(), null);
        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        assertThat(result.getResponse().getContentAsString()).contains("QUOTE_FEES_UNVERIFIED");
    }

    @Test
    void ac22_groupPrivacyHidesOtherCustomers() throws Exception {
        String customer1 = login("customer1", "customer123");
        String customer2 = login("customer2", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));
        postJson("/api/customer/group-buys/" + groupId + "/participate", customer1, Map.of("quantity", 40), "privacy-1");

        JsonNode customerView = json(apiGet("/api/customer/group-buys/" + groupId, customer2));
        assertThat(customerView.has("participants")).isFalse();
        assertThat(customerView.toString()).doesNotContain("TR-C1");
    }

    @Test
    void ac26_postFreezeWithdrawalRecalculatesEffectiveQuantity() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));
        postJson("/api/customer/group-buys/" + groupId + "/participate", customer, Map.of("quantity", 100), "freeze-1");

        var group = groupBuyRepository.findById(groupId).orElseThrow();
        group.setDeadlineAt(Instant.now().minus(1, ChronoUnit.SECONDS));
        groupBuyRepository.save(group);
        groupBuyService.closeIfDue(groupId);
        json(apiPost("/api/admin/group-buys/" + groupId + "/result", operator,
                Map.of("formed", true, "reason", "verified")));

        JsonNode admin = json(apiGet("/api/admin/group-buys/" + groupId, operator));
        long participationId = admin.get("participants").get(0).get("id").asLong();
        JsonNode updated = json(apiPost("/api/admin/group-buys/" + groupId + "/participations/"
                + participationId + "/approve-withdrawal", operator,
                Map.of("reason", "customer request", "quantity", 20)));
        assertThat(updated.get("currentEffectiveQty").decimalValue()).isEqualByComparingTo("80");
        assertThat(updated.get("procurementPaused").asBoolean()).isTrue();

        long followUpId = json(apiGet("/api/customer/follow-ups", customer)).get("items").get(0).get("id").asLong();
        json(apiPost("/api/admin/follow-ups/" + followUpId + "/release", operator,
                Map.of("paymentVerified", true, "goodsLocked", true, "procurementReleased", true)));
        settingRepository.findById(SettingService.PROCUREMENT_POLICY_CONFIGURED).ifPresent(setting -> {
            setting.setValue("true");
            settingRepository.save(setting);
        });
        MvcResult result = postJson("/api/admin/follow-ups/" + followUpId + "/start-procurement",
                operator, Map.of("note", "try"), null);
        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        assertThat(result.getResponse().getContentAsString()).contains("GROUP_PAUSED");
    }

    @Test
    void ac29_directMoqBlocksIndependentAcceptance() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        Map<String, Object> draft = quotePayload(new BigDecimal("20"), new BigDecimal("100"), true, false);
        long quoteId = id(postJson("/api/admin/demands/" + demandId + "/quotes", operator, draft, null));
        json(apiPost("/api/admin/quotes/" + quoteId + "/publish", operator, Map.of()));

        MvcResult result = postJson("/api/customer/quotes/" + quoteId + "/accept", customer,
                Map.of("versionNo", 1, "expectedDemandVersionNo", 1), "moq-accept");
        assertThat(result.getResponse().getStatus()).isEqualTo(422);
        assertThat(result.getResponse().getContentAsString()).contains("MOQ_NOT_MET");
    }

    @Test
    void ac30_groupJoinWithoutDemandCreatesOneBoundDemand() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long groupId = createPublishedGroup(operator, Instant.now().plus(1, ChronoUnit.HOURS));

        JsonNode first = json(postJson("/api/customer/group-buys/" + groupId + "/participate", customer,
                Map.of("quantity", 40), "no-demand-1"));
        JsonNode replay = json(postJson("/api/customer/group-buys/" + groupId + "/participate", customer,
                Map.of("quantity", 40), "no-demand-1"));
        assertThat(first.get("myDemandId").asLong()).isEqualTo(replay.get("myDemandId").asLong());

        JsonNode demands = json(apiGet("/api/customer/demands", customer));
        assertThat(demands.get("total").asLong()).isEqualTo(1);
    }

    @Test
    void customerCanRegisterAndSignIn() throws Exception {
        String username = "buyer" + (System.nanoTime() % 100000);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyName", "Demo Trading LLC");
        payload.put("contactName", "Ayse Yilmaz");
        payload.put("username", username);
        payload.put("password", "Secret123!");
        payload.put("country", "TR");
        payload.put("contactChannel", "ayse@example.com");
        payload.put("timezone", "Europe/Istanbul");

        MvcResult registered = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload))).andReturn();
        assertThat(registered.getResponse().getStatus()).isEqualTo(200);
        JsonNode account = json(registered);
        assertThat(account.get("token").asText()).isNotBlank();
        assertThat(account.get("customer").get("name").asText()).isEqualTo("Demo Trading LLC");
        assertThat(account.get("customer").get("code").asText()).startsWith("TR-");

        String token = login(username, "Secret123!");
        assertThat(token).isNotBlank();

        MvcResult duplicate = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload))).andReturn();
        assertThat(duplicate.getResponse().getStatus()).isEqualTo(409);
    }

    @Test
    void shippingStandardIsVisibleAndDownloadableAfterAcceptance() throws Exception {
        String customer = login("customer1", "customer123");
        String otherCustomer = login("customer2", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));
        json(postJson("/api/customer/quotes/" + quoteId + "/accept", customer,
                Map.of("versionNo", 1, "expectedDemandVersionNo", 1), "shipping-accept-1"));

        long attachmentId = uploadDocx(operator, "shipping-standard.docx");
        JsonNode saved = json(apiPut("/api/admin/quotes/" + quoteId + "/shipping-standard", operator,
                Map.of("note", "Cartons 40x30x30, shipping marks required",
                        "attachmentIds", List.of(attachmentId))));
        assertThat(saved.get("note").asText()).contains("Cartons");
        assertThat(saved.get("attachments")).hasSize(1);
        assertThat(saved.get("uploadedByName").asText()).isEqualTo("operator");
        assertThat(saved.get("uploadedAt").asText()).isNotBlank();

        JsonNode adminView = json(apiGet("/api/admin/quotes/" + quoteId, operator));
        assertThat(adminView.get("shippingStandard").get("note").asText()).contains("Cartons");
        JsonNode customerView = json(apiGet("/api/customer/quotes/" + quoteId, customer));
        assertThat(customerView.get("shippingStandard").get("note").asText()).contains("Cartons");
        JsonNode customerAttachment = customerView.get("shippingStandard").get("attachments").get(0);
        assertThat(customerAttachment.get("fileName").asText()).isEqualTo("shipping-standard.docx");

        MvcResult download = mockMvc.perform(get(customerAttachment.get("url").asText())
                .header("Authorization", bearer(customer))).andReturn();
        assertThat(download.getResponse().getStatus()).isEqualTo(200);
        assertThat(download.getResponse().getContentAsByteArray()).isNotEmpty();

        MvcResult foreignDownload = mockMvc.perform(get(customerAttachment.get("url").asText())
                .header("Authorization", bearer(otherCustomer))).andReturn();
        assertThat(foreignDownload.getResponse().getStatus()).isEqualTo(404);
        MvcResult foreignQuote = apiGet("/api/customer/quotes/" + quoteId, otherCustomer);
        assertThat(foreignQuote.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void shippingStandardCannotBeUploadedBeforeAcceptance() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));
        long attachmentId = uploadDocx(operator, "too-early.docx");

        MvcResult blocked = apiPut("/api/admin/quotes/" + quoteId + "/shipping-standard", operator,
                Map.of("note", "Should be rejected", "attachmentIds", List.of(attachmentId)));
        assertThat(blocked.getResponse().getStatus()).isEqualTo(422);
        assertThat(blocked.getResponse().getContentAsString()).contains("QUOTE_NOT_ACCEPTED");

        JsonNode customerView = json(apiGet("/api/customer/quotes/" + quoteId, customer));
        assertThat(customerView.path("shippingStandard").isMissingNode()
                || customerView.path("shippingStandard").isNull()).isTrue();
    }

    @Test
    void shippingStandardCanBeReplacedAndAttachmentsRemoved() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));
        json(postJson("/api/customer/quotes/" + quoteId + "/accept", customer,
                Map.of("versionNo", 1, "expectedDemandVersionNo", 1), "shipping-accept-2"));

        long first = uploadDocx(operator, "first-standard.docx");
        long second = uploadDocx(operator, "second-standard.docx");
        json(apiPut("/api/admin/quotes/" + quoteId + "/shipping-standard", operator,
                Map.of("note", "version one", "attachmentIds", List.of(first))));

        JsonNode replaced = json(apiPut("/api/admin/quotes/" + quoteId + "/shipping-standard", operator,
                Map.of("note", "version two", "attachmentIds", List.of(second))));
        assertThat(replaced.get("note").asText()).isEqualTo("version two");
        assertThat(replaced.get("attachments")).hasSize(1);
        assertThat(replaced.get("attachments").get(0).get("id").asLong()).isEqualTo(second);

        JsonNode cleared = json(apiPut("/api/admin/quotes/" + quoteId + "/shipping-standard", operator,
                Map.of("note", "", "attachmentIds", List.of())));
        assertThat(cleared.get("attachments")).isEmpty();
    }

    @Test
    void docxAttachmentCanBeUploadedAndBoundToDemand() throws Exception {
        String customer = login("customer1", "customer123");
        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file", "specification.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes());
        MvcResult upload = mockMvc.perform(multipart("/api/attachments")
                .file(file).header("Authorization", bearer(customer))).andReturn();
        assertThat(upload.getResponse().getStatus()).isEqualTo(200);
        long attachmentId = json(upload).get("id").asLong();

        Map<String, Object> payload = demandPayload(new BigDecimal("10"));
        payload.put("attachmentIds", List.of(attachmentId));
        long demandId = id(postJson("/api/customer/demands", customer, payload, "docx-demand"));

        JsonNode detail = json(apiGet("/api/customer/demands/" + demandId, customer));
        assertThat(detail.get("attachments").size()).isEqualTo(1);
        assertThat(detail.get("attachments").get(0).get("fileName").asText()).isEqualTo("specification.docx");
    }

    @Test
    void productDraftIsHiddenUntilPublishedAndArchivedHidesItAgain() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");

        JsonNode draft = json(postJson("/api/admin/products", operator, productPayload(), null));
        long productId = draft.get("id").asLong();
        assertThat(draft.get("status").asText()).isEqualTo("DRAFT");

        JsonNode hidden = json(apiGet("/api/customer/products", customer));
        assertThat(hidden.get("total").asLong()).isZero();

        JsonNode published = json(apiPost("/api/admin/products/" + productId + "/publish",
                operator, Map.of()));
        assertThat(published.get("status").asText()).isEqualTo("PUBLISHED");

        JsonNode visible = json(apiGet("/api/customer/products", customer));
        assertThat(visible.get("total").asLong()).isEqualTo(1);
        JsonNode detail = json(apiGet("/api/customer/products/" + productId, customer));
        assertThat(detail.get("name").asText()).contains("Anker");

        json(apiPost("/api/admin/products/" + productId + "/archive", operator, Map.of()));
        MvcResult afterArchive = apiGet("/api/customer/products/" + productId, customer);
        assertThat(afterArchive.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    void domesticGroupForcesChinaDestinationAndFreeShipping() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        Map<String, Object> payload = groupPayload("Domestic group", "TR", "Istanbul",
                Instant.now().plus(1, ChronoUnit.HOURS));
        payload.put("scope", "DOMESTIC");
        payload.put("shippingFee", new BigDecimal("25.00"));
        JsonNode created = json(apiPost("/api/admin/group-buys", operator, payload));
        assertThat(created.get("scope").asText()).isEqualTo("DOMESTIC");
        assertThat(created.get("destinationCountry").asText()).isEqualTo("CN");
        assertThat(created.path("destinationDetail").isMissingNode()
                || created.path("destinationDetail").isNull()).isTrue();
        assertThat(created.get("shippingFee").decimalValue()).isEqualByComparingTo("0");
        long groupId = created.get("id").asLong();

        JsonNode published = json(apiPost("/api/admin/group-buys/" + groupId + "/publish", operator, Map.of()));
        assertThat(published.get("status").asText()).isEqualTo("RECRUITING");
        assertThat(published.get("scope").asText()).isEqualTo("DOMESTIC");
        assertThat(published.get("shippingFee").decimalValue()).isEqualByComparingTo("0");

        JsonNode joined = json(postJson("/api/customer/group-buys/" + groupId + "/participate", customer,
                Map.of("quantity", 40), "domestic-join"));
        assertThat(joined.get("scope").asText()).isEqualTo("DOMESTIC");
        assertThat(joined.get("shippingFee").decimalValue()).isEqualByComparingTo("0");
        long demandId = joined.get("myDemandId").asLong();
        JsonNode demand = json(apiGet("/api/customer/demands/" + demandId, customer));
        JsonNode version = demand.get("currentVersion");
        assertThat(version.get("destinationCountry").asText()).isEqualTo("CN");
        assertThat(version.path("destinationDetail").isMissingNode()
                || version.path("destinationDetail").isNull()).isTrue();

        JsonNode domesticPage = json(apiGet("/api/customer/group-buys?scope=DOMESTIC", customer));
        assertThat(domesticPage.get("total").asLong()).isEqualTo(1);
        assertThat(domesticPage.get("items").get(0).get("scope").asText()).isEqualTo("DOMESTIC");
        JsonNode overseasPage = json(apiGet("/api/customer/group-buys?scope=OVERSEAS", customer));
        assertThat(overseasPage.get("total").asLong()).isZero();
        JsonNode adminDomestic = json(apiGet("/api/admin/group-buys?scope=DOMESTIC", operator));
        assertThat(adminDomestic.get("total").asLong()).isEqualTo(1);
        JsonNode adminOverseas = json(apiGet("/api/admin/group-buys?scope=OVERSEAS", operator));
        assertThat(adminOverseas.get("total").asLong()).isZero();
    }

    @Test
    void overseasGroupDefaultsScopeAndKeepsShippingFee() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        Map<String, Object> legacy = groupPayload("Legacy overseas group", "TR", "Istanbul",
                Instant.now().plus(1, ChronoUnit.HOURS));
        JsonNode legacyCreated = json(apiPost("/api/admin/group-buys", operator, legacy));
        assertThat(legacyCreated.get("scope").asText()).isEqualTo("OVERSEAS");
        assertThat(legacyCreated.get("shippingFee").decimalValue()).isEqualByComparingTo("0");
        assertThat(legacyCreated.get("destinationCountry").asText()).isEqualTo("TR");
        assertThat(legacyCreated.get("destinationDetail").asText()).isEqualTo("Istanbul");
        json(apiPost("/api/admin/group-buys/" + legacyCreated.get("id").asLong() + "/publish",
                operator, Map.of()));

        Map<String, Object> paid = groupPayload("Overseas group with shipping", "TR", "Istanbul",
                Instant.now().plus(1, ChronoUnit.HOURS));
        paid.put("scope", "OVERSEAS");
        paid.put("shippingFee", new BigDecimal("25.50"));
        JsonNode paidCreated = json(apiPost("/api/admin/group-buys", operator, paid));
        assertThat(paidCreated.get("scope").asText()).isEqualTo("OVERSEAS");
        assertThat(paidCreated.get("shippingFee").decimalValue()).isEqualByComparingTo("25.50");
        long paidId = paidCreated.get("id").asLong();
        json(apiPost("/api/admin/group-buys/" + paidId + "/publish", operator, Map.of()));
        JsonNode adminDetail = json(apiGet("/api/admin/group-buys/" + paidId, operator));
        assertThat(adminDetail.get("shippingFee").decimalValue()).isEqualByComparingTo("25.50");
        assertThat(adminDetail.get("scope").asText()).isEqualTo("OVERSEAS");

        JsonNode overseasPage = json(apiGet("/api/customer/group-buys?scope=OVERSEAS", customer));
        assertThat(overseasPage.get("total").asLong()).isEqualTo(2);
        JsonNode domesticPage = json(apiGet("/api/customer/group-buys?scope=DOMESTIC", customer));
        assertThat(domesticPage.get("total").asLong()).isZero();
    }

    @Test
    void groupScopeValidationRejectsInvalidTerms() throws Exception {
        String operator = login("operator", "operator123");
        Map<String, Object> missingDestination = groupPayload("Missing destination", "TR", "Istanbul",
                Instant.now().plus(1, ChronoUnit.HOURS));
        missingDestination.remove("destinationCountry");
        MvcResult missingDest = postJson("/api/admin/group-buys", operator, missingDestination, null);
        assertThat(missingDest.getResponse().getStatus()).isEqualTo(400);

        Map<String, Object> negativeFee = groupPayload("Negative fee", "TR", "Istanbul",
                Instant.now().plus(1, ChronoUnit.HOURS));
        negativeFee.put("shippingFee", new BigDecimal("-1"));
        MvcResult negative = postJson("/api/admin/group-buys", operator, negativeFee, null);
        assertThat(negative.getResponse().getStatus()).isEqualTo(400);
    }

    @Test
    void ac17_procurementPolicyGate() throws Exception {
        String customer = login("customer1", "customer123");
        String operator = login("operator", "operator123");
        long demandId = createDemand(customer);
        long quoteId = publishQuote(operator, demandId, new BigDecimal("10"), new BigDecimal("10"));
        JsonNode accepted = json(postJson("/api/customer/quotes/" + quoteId + "/accept", customer,
                Map.of("versionNo", 1, "expectedDemandVersionNo", 1), "accept-policy"));
        long followUpId = accepted.get("followUpId").asLong();

        json(apiPost("/api/admin/follow-ups/" + followUpId + "/release", operator,
                Map.of("paymentVerified", true, "goodsLocked", true, "procurementReleased", true)));
        MvcResult blocked = postJson("/api/admin/follow-ups/" + followUpId + "/start-procurement",
                operator, Map.of("note", "blocked"), null);
        assertThat(blocked.getResponse().getStatus()).isEqualTo(422);
        assertThat(blocked.getResponse().getContentAsString()).contains("PROCUREMENT_POLICY_NOT_CONFIGURED");

        jsonPut("/api/admin/settings", operator,
                Map.of("procurement.policy.configured", "true", "procurement.policy.note", "test policy"));
        MvcResult allowed = postJson("/api/admin/follow-ups/" + followUpId + "/start-procurement",
                operator, Map.of("note", "allowed"), null);
        assertThat(allowed.getResponse().getStatus()).isEqualTo(200);
        assertThat(json(allowed).get("stage").asText()).isEqualTo("PROCUREMENT");
    }

    /* ---------------- helpers ---------------- */

    private void deleteTableIfPresent(String table) {
        try {
            jdbcTemplate.execute("DELETE FROM " + table);
        } catch (DataAccessException ignored) {
            // table does not exist in this profile's schema
        }
    }

    private Customer customer(String code, String name) {
        Customer customer = new Customer();
        customer.setCode(code);
        customer.setName(name);
        customer.setContactName("Contact " + code);
        customer.setContactChannel("+90 555 000 0000");
        customer.setCountry("TR");
        customer.setSegment(CustomerSegment.MID_SELLER);
        customer.setTimezone("Europe/Istanbul");
        customer.setStatus(CustomerStatus.ACTIVE);
        return customerRepository.save(customer);
    }

    private AppUser user(String username, String password, UserRole role, Long customerId) {
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setDisplayName(username);
        user.setRole(role);
        user.setCustomerId(customerId);
        user.setStatus(AccountStatus.ACTIVE);
        return userRepository.save(user);
    }

    protected String login(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password))))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return json(result).get("token").asText();
    }

    private long createDemand(String token) throws Exception {
        return id(postJson("/api/customer/demands", token, demandPayload(new BigDecimal("10")), null));
    }

    protected long uploadDocx(String token, String fileName) throws Exception {
        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file", fileName,
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes());
        MvcResult upload = mockMvc.perform(multipart("/api/attachments")
                .file(file).header("Authorization", bearer(token))).andReturn();
        assertThat(upload.getResponse().getStatus()).isEqualTo(200);
        return json(upload).get("id").asLong();
    }

    protected byte[] docxBytes() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<document/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }

    private Map<String, Object> productPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", "Anker 737 Power Bank");
        payload.put("subtitle", "24000mAh 65W");
        payload.put("description", "Demo catalogue item");
        payload.put("category", "Power");
        payload.put("brand", "Anker");
        payload.put("sku", "ANK-737");
        payload.put("spec", "A1289 24000mAh 65W");
        payload.put("unit", "pcs");
        payload.put("moq", new BigDecimal("20"));
        payload.put("priceAmount", new BigDecimal("38.50"));
        payload.put("currency", "USD");
        payload.put("priceNote", "Reference price");
        return payload;
    }

    private Map<String, Object> demandPayload(BigDecimal quantity) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "Anker 737 Power Bank");
        payload.put("description", "24000mAh 65W");
        payload.put("spec", "A1289 24000mAh");
        payload.put("quantity", quantity);
        payload.put("unit", "pcs");
        payload.put("destinationCountry", "TR");
        payload.put("destinationCity", "Istanbul");
        payload.put("destinationDetail", "Warehouse");
        return payload;
    }

    private Map<String, Object> quotePayload(BigDecimal quantity, BigDecimal moq, boolean verified,
                                             boolean unknownCost) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("quoteType", "FORMAL");
        payload.put("productName", "Anker 737 Power Bank");
        payload.put("spec", "A1289 24000mAh");
        payload.put("quantity", quantity);
        payload.put("unit", "pcs");
        payload.put("unitPrice", new BigDecimal("38.50"));
        payload.put("shippingFee", new BigDecimal("120.00"));
        payload.put("taxFee", BigDecimal.ZERO);
        payload.put("serviceFee", new BigDecimal("40.00"));
        payload.put("discount", BigDecimal.ZERO);
        payload.put("currency", "USD");
        payload.put("customerMoq", moq);
        payload.put("hasUnknownCost", unknownCost);
        payload.put("feesVerified", verified);
        payload.put("destination", "TR / Istanbul / Warehouse");
        payload.put("deliveryTerms", "12-18 days estimate");
        payload.put("leadTimeDays", 18);
        payload.put("validUntil", Instant.now().plus(7, ChronoUnit.DAYS).toString());
        payload.put("validTimezone", "Europe/Istanbul");
        payload.put("termsText", "Procurement intent only");
        payload.put("fees", List.of());
        return payload;
    }

    private long publishQuote(String operator, long demandId, BigDecimal quantity, BigDecimal moq) throws Exception {
        Map<String, Object> draft = quotePayload(quantity, moq, true, false);
        long quoteId = id(postJson("/api/admin/demands/" + demandId + "/quotes", operator, draft, null));
        json(apiPost("/api/admin/quotes/" + quoteId + "/publish", operator, Map.of()));
        return quoteId;
    }

    private long createPublishedGroup(String operator, Instant deadline) throws Exception {
        Map<String, Object> payload = groupPayload("Anker 737 group", "TR", "Istanbul", deadline);
        long groupId = id(postJson("/api/admin/group-buys", operator, payload, null));
        json(apiPost("/api/admin/group-buys/" + groupId + "/publish", operator, Map.of()));
        return groupId;
    }

    private Map<String, Object> groupPayload(String title, String destinationCountry,
                                             String destinationDetail, Instant deadline) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        payload.put("skuCode", "ANK-737");
        payload.put("productName", "Anker 737 Power Bank");
        payload.put("spec", "A1289 24000mAh");
        payload.put("unit", "pcs");
        payload.put("stepQty", new BigDecimal("20"));
        payload.put("moq", new BigDecimal("100"));
        payload.put("minParticipantQty", new BigDecimal("20"));
        payload.put("priceAmount", new BigDecimal("36.00"));
        payload.put("currency", "USD");
        payload.put("priceTerms", "MOQ price");
        payload.put("destinationCountry", destinationCountry);
        payload.put("destinationDetail", destinationDetail);
        payload.put("deadlineAt", deadline.toString());
        payload.put("deadlineTimezone", "Europe/Istanbul");
        payload.put("exitRule", "allowed before deadline");
        payload.put("failureRule", "no purchase order");
        payload.put("serviceTerms", "manual verification");
        return payload;
    }

    private MvcResult apiGet(String url, String token) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
                .header("Authorization", bearer(token))).andReturn();
    }

    private MvcResult apiPost(String url, String token, Object body) throws Exception {
        return postJson(url, token, body, null);
    }

    private MvcResult postJson(String url, String token, Object body, String idempotencyKey) throws Exception {
        var request = post(url).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mockMvc.perform(request).andReturn();
    }

    private MvcResult apiPut(String url, String token, Object body) throws Exception {
        return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))).andReturn();
    }

    private MvcResult jsonPut(String url, String token, Object body) throws Exception {
        return apiPut(url, token, body);
    }

    private JsonNode json(MvcResult result, boolean check) throws Exception {
        return json(result);
    }

    private long id(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString())
                .isEqualTo(200);
        return json(result).get("id").asLong();
    }

    protected String bearer(String token) {
        return "Bearer " + token;
    }

    protected JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}

