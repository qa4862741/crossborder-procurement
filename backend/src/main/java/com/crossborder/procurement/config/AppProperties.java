package com.crossborder.procurement.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Upload upload = new Upload();
    private Storage storage = new Storage();
    private Demo demo = new Demo();

    @Getter
    @Setter
    public static class Jwt {
        private String secret;
        private long ttlHours = 12;
    }

    @Getter
    @Setter
    public static class Upload {
        private String dir = "./storage";
        private long maxSizeBytes = 10 * 1024 * 1024;
        private int maxFiles = 9;
    }

    @Getter
    @Setter
    public static class Storage {
        /** {@code file}: local directory (h2/mysql default); {@code db}: PostgreSQL attachment_blob. */
        private String mode = "file";
    }

    @Getter
    @Setter
    public static class Demo {
        private boolean enabled = false;
    }
}
