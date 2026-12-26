package com.crossborder.procurement.service.storage;

import com.crossborder.procurement.common.ApiException;
import com.crossborder.procurement.config.AppProperties;
import com.crossborder.procurement.domain.Attachment;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Historical local-disk attachment storage ({@code app.storage.mode=file}, the
 * default for the h2 and mysql profiles). Behaviour is unchanged: one file per
 * attachment named {@code storedName} under {@code app.upload.dir}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.storage", name = "mode", havingValue = "file", matchIfMissing = true)
public class FileAttachmentBlobStore implements AttachmentBlobStore {

    private final AppProperties properties;

    private Path root;

    @PostConstruct
    void initialize() {
        try {
            root = Path.of(properties.getUpload().getDir()).toAbsolutePath().normalize();
            Files.createDirectories(root);
            log.info("Attachment storage mode: file (directory: {})", root);
        } catch (IOException ex) {
            throw new IllegalStateException("无法创建附件存储目录: " + properties.getUpload().getDir(), ex);
        }
    }

    @Override
    public String mode() {
        return "file";
    }

    @Override
    public void store(Attachment attachment, byte[] bytes) {
        Path target = resolve(attachment.getStoredName());
        try {
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("保存附件失败", ex);
        }
    }

    @Override
    public Resource open(Attachment attachment) {
        Path path = resolve(attachment.getStoredName());
        if (!Files.exists(path)) {
            throw ApiException.notFound("附件文件不存在");
        }
        return new FileSystemResource(path);
    }

    @Override
    public void delete(Attachment attachment) {
        try {
            Files.deleteIfExists(resolve(attachment.getStoredName()));
        } catch (IOException | RuntimeException ignored) {
            // best effort cleanup
        }
    }

    private Path resolve(String storedName) {
        Path path = root.resolve(storedName).normalize();
        if (!path.startsWith(root)) {
            throw ApiException.badRequest("FILE_PATH_INVALID", "非法文件名");
        }
        return path;
    }
}
