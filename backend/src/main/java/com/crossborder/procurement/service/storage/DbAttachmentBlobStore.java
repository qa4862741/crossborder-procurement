package com.crossborder.procurement.service.storage;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.domain.Attachment;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

/**
 * Database attachment storage ({@code app.storage.mode=db}, the default for the
 * postgres profile). Bytes live in the PostgreSQL {@code attachment_blob} table
 * (BYTEA), so Render free instances can lose their disk without losing uploads.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.storage", name = "mode", havingValue = "db")
public class DbAttachmentBlobStore implements AttachmentBlobStore {

    private static final String UPSERT = """
            INSERT INTO attachment_blob (attachment_id, content, created_at, updated_at)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (attachment_id)
            DO UPDATE SET content = EXCLUDED.content, updated_at = EXCLUDED.updated_at
            """;
    private static final String SELECT = "SELECT content FROM attachment_blob WHERE attachment_id = ?";
    private static final String DELETE = "DELETE FROM attachment_blob WHERE attachment_id = ?";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectProvider<Flyway> flywayProvider;

    @PostConstruct
    void verifySchema() {
        // Make sure Flyway has migrated before probing the blob table so a
        // missing table fails fast with an actionable message at startup.
        flywayProvider.getIfAvailable();
        try {
            jdbcTemplate.query("SELECT attachment_id, content FROM attachment_blob WHERE 1 = 0", rs -> {
                // no rows expected; probe only validates that the table exists
            });
        } catch (DataAccessException ex) {
            throw new IllegalStateException(
                    "STORAGE_MODE=db 需要 attachment_blob 表，请使用 postgres profile 并确认 V10 迁移已执行", ex);
        }
        log.info("Attachment storage mode: db (PostgreSQL table attachment_blob)");
    }

    @Override
    public String mode() {
        return "db";
    }

    @Override
    public void store(Attachment attachment, byte[] bytes) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(UPSERT);
            statement.setLong(1, attachment.getId());
            statement.setBytes(2, bytes);
            statement.setTimestamp(3, now);
            statement.setTimestamp(4, now);
            return statement;
        });
    }

    @Override
    public Resource open(Attachment attachment) {
        List<byte[]> rows = jdbcTemplate.query(SELECT, (rs, rowNum) -> rs.getBytes(1), attachment.getId());
        byte[] content = rows.isEmpty() ? null : rows.get(0);
        if (content == null) {
            throw ApiException.notFound("附件文件不存在");
        }
        return new ByteArrayResource(content);
    }

    @Override
    public void delete(Attachment attachment) {
        try {
            jdbcTemplate.update(DELETE, attachment.getId());
        } catch (RuntimeException ignored) {
            // best effort cleanup
        }
    }
}
