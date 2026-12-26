package com.crossborder.procurement.config;

import org.springframework.context.annotation.Configuration;

/**
 * Fails fast on an unknown {@code app.storage.mode} instead of leaving the
 * application without an {@link com.crossborder.procurement.service.storage.AttachmentBlobStore}.
 */
@Configuration
public class StorageConfig {

    public StorageConfig(AppProperties properties) {
        String mode = properties.getStorage() == null ? null : properties.getStorage().getMode();
        if (!"file".equals(mode) && !"db".equals(mode)) {
            throw new IllegalStateException(
                    "app.storage.mode 仅支持 file 或 db，当前值: " + mode + "（请检查 STORAGE_MODE 环境变量）");
        }
    }
}
