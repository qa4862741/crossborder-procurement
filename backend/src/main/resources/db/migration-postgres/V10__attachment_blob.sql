-- Attachment binaries for STORAGE_MODE=db (the postgres profile's default).
-- Render free web services use an ephemeral disk, so the bytes are stored next
-- to the attachment metadata in Neon instead of on the local filesystem.
-- Kept in a separate table so the existing JPA entities, Flyway schema
-- validation and the file storage mode stay untouched.
CREATE TABLE attachment_blob (
    attachment_id BIGINT NOT NULL,
    content BYTEA NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (attachment_id),
    CONSTRAINT fk_attachment_blob_attachment FOREIGN KEY (attachment_id)
        REFERENCES attachment (id) ON DELETE CASCADE
);
