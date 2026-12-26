package com.crossborder.procurement;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;

/**
 * Starts one real PostgreSQL server per test JVM using io.zonky.test:embedded-postgres
 * (the platform binaries are pulled through Maven, so no Docker and no local
 * PostgreSQL installation are needed). Each test class creates its own database
 * on the shared server.
 */
final class EmbeddedPostgresSupport {

    private static EmbeddedPostgres postgres;

    private EmbeddedPostgresSupport() {
    }

    static synchronized EmbeddedPostgres instance() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.builder().start();
            } catch (IOException ex) {
                throw new IllegalStateException("无法启动嵌入式 PostgreSQL", ex);
            }
            EmbeddedPostgres started = postgres;
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    started.close();
                } catch (Exception ignored) {
                    // JVM is exiting
                }
            }, "embedded-postgres-shutdown"));
        }
        return postgres;
    }

    static int port() {
        return instance().getPort();
    }

    static String createDatabase(String prefix) {
        EmbeddedPostgres server = instance();
        String name = (prefix + "_" + Long.toString(System.nanoTime(), 36)).toLowerCase(Locale.ROOT);
        try (Connection connection = server.getPostgresDatabase().getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException ex) {
            throw new IllegalStateException("无法创建嵌入式 PostgreSQL 数据库 " + name, ex);
        }
        return name;
    }
}
