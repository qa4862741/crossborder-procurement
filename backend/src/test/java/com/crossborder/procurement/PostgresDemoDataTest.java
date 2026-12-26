package com.crossborder.procurement;

import com.crossborder.procurement.service.AttachmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Boots the postgres profile with DEMO_DATA=true against embedded PostgreSQL,
 * exercises the DB_* field configuration path (no DATABASE_URL) and verifies
 * DemoDataInitializer works with STORAGE_MODE=db (demo product images in
 * attachment_blob, downloadable through /api/attachments/{id}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
class PostgresDemoDataTest {

    private static final String DATABASE = EmbeddedPostgresSupport.createDatabase("demo");

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("DB_HOST", () -> "localhost");
        registry.add("DB_PORT", () -> String.valueOf(EmbeddedPostgresSupport.port()));
        registry.add("DB_NAME", () -> DATABASE);
        registry.add("DB_USER", () -> "postgres");
        registry.add("DB_PASSWORD", () -> "");
        registry.add("DB_SSLMODE", () -> "disable");
        registry.add("STORAGE_MODE", () -> "db");
        registry.add("DEMO_DATA", () -> "true");
        registry.add("JWT_SECRET", () -> "test-only-secret-key-crossborder-procurement-postgres-demo-0123456789");
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private AttachmentService attachmentService;
    @Autowired
    private Environment environment;

    @Test
    void healthEndpointIsPublicAndReportsUp() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/health")).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentAsString()).contains("\"status\":\"UP\"");
    }

    @Test
    void demoDataSeedsUsersProductsAndPostgresAttachmentBlobs() throws Exception {
        assertThat(attachmentService.storageMode()).isEqualTo("db");
        assertThat(environment.getProperty("spring.h2.console.enabled", Boolean.class, true)).isFalse();

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM customer", Integer.class)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM app_user", Integer.class)).isEqualTo(4);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM product", Integer.class)).isEqualTo(4);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM attachment", Integer.class)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM attachment_blob", Integer.class)).isEqualTo(3);

        List<String> versions = jdbcTemplate.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = true ORDER BY installed_rank",
                String.class);
        assertThat(versions).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");

        // customer1/customer123 login still works and demo catalogue images are served from the DB.
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content("{\"username\":\"customer1\",\"password\":\"customer123\"}")).andReturn();
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        String token = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(login.getResponse().getContentAsString()).get("token").asText();
        assertThat(token).isNotBlank();

        MvcResult products = mockMvc.perform(get("/api/customer/products")
                .header("Authorization", "Bearer " + token)).andReturn();
        assertThat(products.getResponse().getStatus()).isEqualTo(200);
        Map<?, ?> productPage = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readValue(products.getResponse().getContentAsString(), Map.class);
        assertThat(((Number) productPage.get("total")).intValue()).isEqualTo(3);
        List<?> items = (List<?>) productPage.get("items");
        Map<?, ?> first = (Map<?, ?>) items.get(0);
        String imageUrl = String.valueOf(first.get("imageUrl"));
        assertThat(imageUrl).startsWith("/api/attachments/");

        MvcResult image = mockMvc.perform(get(imageUrl).header("Authorization", "Bearer " + token)).andReturn();
        assertThat(image.getResponse().getStatus()).isEqualTo(200);
        assertThat(image.getResponse().getContentType()).isEqualTo("image/png");
        byte[] bytes = image.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(100);
        assertThat(bytes[0] & 0xFF).isEqualTo(0x89);
        assertThat(bytes[1]).isEqualTo((byte) 'P');
    }
}
