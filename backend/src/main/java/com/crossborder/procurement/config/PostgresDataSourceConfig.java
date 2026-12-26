package com.crossborder.procurement.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;

/**
 * Builds the PostgreSQL {@link DataSource} for the {@code postgres} profile.
 *
 * <p>The connection settings come from {@code DATABASE_URL} or the {@code DB_*} fields
 * (see {@link PostgresDatabaseUrl}); credentials never have to appear in a JDBC URL
 * or in logs. Spring Boot's own DataSource auto-configuration backs off because this
 * bean is present, and Flyway/JPA both use it.</p>
 */
@Slf4j
@Configuration
@Profile("postgres")
public class PostgresDataSourceConfig {

    @Bean
    public DataSource dataSource(Environment environment) {
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(environment);
        HikariConfig config = new HikariConfig();
        config.setPoolName("procurement-postgres");
        config.setDriverClassName("org.postgresql.Driver");
        config.setJdbcUrl(target.jdbcUrl());
        config.setUsername(target.username());
        config.setPassword(target.password() == null ? "" : target.password());
        config.setMaximumPoolSize(intProperty(environment, "DB_POOL_SIZE", 5));
        config.setMinimumIdle(intProperty(environment, "DB_POOL_MIN_IDLE", 1));
        // Neon free compute scales to zero after a few idle minutes; keep pool
        // connections short-lived enough to be refreshed cleanly after a wake-up.
        config.setMaxLifetime(600_000);
        config.setKeepaliveTime(120_000);
        config.setConnectionTimeout(30_000);
        config.setValidationTimeout(5_000);
        log.info("PostgreSQL datasource configured from {} -> {} (user={}, sslmode={}, pool={})",
                target.source(), target.jdbcUrl(), target.username(), target.sslMode(),
                config.getMaximumPoolSize());
        return new HikariDataSource(config);
    }

    private int intProperty(Environment environment, String name, int fallback) {
        String value = environment.getProperty(name);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : fallback;
        } catch (NumberFormatException ex) {
            log.warn("Ignoring invalid {}={} (expected a positive integer)", name, value);
            return fallback;
        }
    }
}
