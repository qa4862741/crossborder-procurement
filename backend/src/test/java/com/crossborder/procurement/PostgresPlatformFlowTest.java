package com.crossborder.procurement;

import com.crossborder.procurement.config.AppProperties;
import com.crossborder.procurement.service.AttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Runs the full shared platform flow suite against a real PostgreSQL server
 * through the {@code postgres} profile (DATABASE_URL URL form, Flyway
 * db/migration-postgres, ddl-auto=validate, STORAGE_MODE=db).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
class PostgresPlatformFlowTest extends AbstractPlatformFlowTest {

    private static final String DATABASE = EmbeddedPostgresSupport.createDatabase("flow");
    private static final String STORAGE_DIR = "target/postgres-test-storage";

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        // Exercises the Neon-style postgres:// URL conversion; sslmode=disable is
        // explicit because the embedded test server runs without TLS.
        registry.add("DATABASE_URL", () -> "postgres://postgres@localhost:"
                + EmbeddedPostgresSupport.port() + "/" + DATABASE + "?sslmode=disable");
        registry.add("STORAGE_MODE", () -> "db");
        registry.add("DEMO_DATA", () -> "false");
        registry.add("JWT_SECRET", () -> "test-only-secret-key-crossborder-procurement-postgres-0123456789");
        registry.add("app.upload.dir", () -> STORAGE_DIR);
    }

    @Autowired
    private AttachmentService attachmentService;
    @Autowired
    private AppProperties appProperties;
    @Autowired
    private Environment environment;

    @Test
    void postgresProfileIsActiveWithPostgresDialectMigrationsAndValidate() {
        assertThat(environment.getActiveProfiles()).contains("postgres");
        assertThat(environment.getProperty("spring.flyway.locations"))
                .isEqualTo("classpath:db/migration-postgres");
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(environment.getProperty("spring.h2.console.enabled", Boolean.class, true)).isFalse();
        assertThat(attachmentService.storageMode()).isEqualTo("db");
        assertThat(appProperties.getStorage().getMode()).isEqualTo("db");

        List<String> versions = jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = true ORDER BY installed_rank",
                String.class);
        assertThat(versions).containsExactly(
                "1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
        // V10 created the attachment_blob table used by STORAGE_MODE=db.
        Integer blobTables = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'attachment_blob'",
                Integer.class);
        assertThat(blobTables).isEqualTo(1);
    }

    @Test
    void allRepositorySearchQueriesWorkOnPostgresWithNullAndTextFilters() throws Exception {
        String operator = login("operator", "operator123");
        String customer = login("customer1", "customer123");

        for (String url : List.of(
                "/api/admin/workbench",
                "/api/admin/metrics",
                "/api/admin/demands",
                "/api/admin/demands?q=DM",
                "/api/admin/group-buys",
                "/api/admin/group-buys?q=group&scope=OVERSEAS",
                "/api/admin/follow-ups",
                "/api/admin/follow-ups?q=FO",
                "/api/admin/exceptions",
                "/api/admin/exceptions?q=EX&type=LOGISTICS_DELAY",
                "/api/admin/products",
                "/api/admin/products?q=Anker",
                "/api/admin/audit-logs",
                "/api/admin/audit-logs?objectType=DEMAND&objectId=1&action=CREATE",
                "/api/admin/customers",
                "/api/admin/users",
                "/api/admin/settings")) {
            MvcResult result = mockMvc.perform(get(url).header("Authorization", bearer(operator))).andReturn();
            assertThat(result.getResponse().getStatus()).as(url + " -> " + result.getResponse().getContentAsString())
                    .isEqualTo(200);
        }

        for (String url : List.of(
                "/api/auth/me",
                "/api/notifications",
                "/api/notifications/unread-count",
                "/api/customer/demands",
                "/api/customer/exceptions",
                "/api/customer/follow-ups",
                "/api/customer/products",
                "/api/customer/products?q=Anker",
                "/api/customer/products?category=Power",
                "/api/customer/products/categories",
                "/api/customer/group-buys",
                "/api/customer/group-buys?scope=OVERSEAS")) {
            MvcResult result = mockMvc.perform(get(url).header("Authorization", bearer(customer))).andReturn();
            assertThat(result.getResponse().getStatus()).as(url + " -> " + result.getResponse().getContentAsString())
                    .isEqualTo(200);
        }
    }

    @Test
    void attachmentBytesAreStoredInPostgresAndServedWithSameApi() throws Exception {
        String customer = login("customer1", "customer123");
        long attachmentId = uploadDocx(customer, "db-storage.docx");
        byte[] expected = docxBytes();

        // Metadata stays in attachment; the bytes live in attachment_blob.
        String storedName = jdbcTemplate.queryForObject(
                "SELECT stored_name FROM attachment WHERE id = ?", String.class, attachmentId);
        byte[] blob = jdbcTemplate.queryForObject(
                "SELECT content FROM attachment_blob WHERE attachment_id = ?", byte[].class, attachmentId);
        assertThat(blob).isEqualTo(expected);
        String sha256 = jdbcTemplate.queryForObject(
                "SELECT sha256 FROM attachment WHERE id = ?", String.class, attachmentId);
        assertThat(sha256).hasSize(64);
        assertThat(Files.exists(Path.of(STORAGE_DIR, storedName))).isFalse();

        MvcResult download = mockMvc.perform(get("/api/attachments/" + attachmentId)
                .header("Authorization", bearer(customer))).andReturn();
        assertThat(download.getResponse().getStatus()).isEqualTo(200);
        assertThat(download.getResponse().getContentType())
                .isEqualTo("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
        assertThat(download.getResponse().getContentAsByteArray()).isEqualTo(expected);
    }
}
