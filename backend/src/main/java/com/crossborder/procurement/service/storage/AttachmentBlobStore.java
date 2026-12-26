package com.crossborder.procurement.service.storage;

import com.crossborder.procurement.domain.Attachment;
import org.springframework.core.io.Resource;

/**
 * Binary storage backend for attachments. Attachment metadata always stays in
 * the {@code attachment} table; only the bytes are routed by {@code app.storage.mode}:
 * {@code file} keeps the historical local directory layout, {@code db} stores the
 * bytes in PostgreSQL ({@code attachment_blob}, used on Render's ephemeral disk).
 * All existing attachment URLs and API payloads are identical in both modes.
 */
public interface AttachmentBlobStore {

    /** {@code file} or {@code db}. */
    String mode();

    /** Persists the bytes belonging to an already saved attachment row. */
    void store(Attachment attachment, byte[] bytes);

    /** Returns a readable resource for an authorized attachment. */
    Resource open(Attachment attachment);

    /** Best-effort cleanup used when persisting/uploading fails. */
    void delete(Attachment attachment);
}
