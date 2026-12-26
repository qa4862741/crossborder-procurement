package com.crossborder.procurement.config;

import org.springframework.core.env.Environment;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Resolves the PostgreSQL connection settings for the {@code postgres} profile.
 *
 * <p>Two sources are supported, in priority order:</p>
 * <ol>
 *   <li>{@code DATABASE_URL}, in the {@code postgres://user:password@host:port/db?sslmode=require}
 *       form handed out by Neon (also accepts {@code postgresql://} and a ready-made
 *       {@code jdbc:postgresql://} URL).</li>
 *   <li>The discrete {@code DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD / DB_SSLMODE}
 *       fields, used when {@code DATABASE_URL} is not set.</li>
 * </ol>
 *
 * <p>Neon requires TLS, so {@code sslmode=require} is added whenever the input does not
 * specify one. Local/test databases can opt out explicitly with {@code sslmode=disable}
 * (in {@code DATABASE_URL}) or {@code DB_SSLMODE=disable}.</p>
 */
public final class PostgresDatabaseUrl {

    public static final String DEFAULT_SSL_MODE = "require";
    public static final int DEFAULT_PORT = 5432;

    private PostgresDatabaseUrl() {
    }

    /**
     * @param jdbcUrl  JDBC URL without credentials (safe to log)
     * @param username database user
     * @param password database password
     * @param source   human readable description of where the settings came from
     * @param sslMode  effective sslmode
     */
    public record Target(String jdbcUrl, String username, String password, String source, String sslMode) {
    }

    public static Target resolve(Environment environment) {
        String databaseUrl = trimToNull(environment.getProperty("DATABASE_URL"));
        String explicitJdbc = trimToNull(environment.getProperty("SPRING_DATASOURCE_URL"));
        String envSslMode = normalizeSslMode(environment.getProperty("DB_SSLMODE"));

        if (databaseUrl != null) {
            return fromUrl(databaseUrl, envSslMode);
        }
        if (explicitJdbc != null) {
            String username = firstNonBlank(
                    environment.getProperty("DB_USER"),
                    environment.getProperty("spring.datasource.username"),
                    "");
            String password = firstNonBlank(
                    environment.getProperty("DB_PASSWORD"),
                    environment.getProperty("spring.datasource.password"),
                    "");
            if (explicitJdbc.startsWith("postgres://") || explicitJdbc.startsWith("postgresql://")) {
                return fromUrl(explicitJdbc, envSslMode);
            }
            return new Target(appendSslMode(explicitJdbc, envSslMode), username, password,
                    "SPRING_DATASOURCE_URL", resolveSslMode(explicitJdbc, envSslMode));
        }

        String host = firstNonBlank(environment.getProperty("DB_HOST"), "localhost");
        String portText = firstNonBlank(environment.getProperty("DB_PORT"), String.valueOf(DEFAULT_PORT));
        String database = firstNonBlank(environment.getProperty("DB_NAME"), "procurement");
        String username = firstNonBlank(environment.getProperty("DB_USER"), "postgres");
        String password = environment.getProperty("DB_PASSWORD", "");
        int port;
        try {
            port = Integer.parseInt(portText.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("DB_PORT 必须是数字，当前值: " + portText, ex);
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("DB_PORT 超出范围: " + port);
        }
        String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database
                + "?sslmode=" + envSslMode;
        return new Target(jdbcUrl, username, password, "DB_* fields", envSslMode);
    }

    /**
     * Parses a libpq-style URL into a JDBC URL. Visible for unit tests.
     */
    public static Target fromUrl(String rawUrl, String fallbackSslMode) {
        String url = rawUrl.trim();
        if (url.startsWith("postgresql://")) {
            url = "postgres://" + url.substring("postgresql://".length());
        }
        if (!url.startsWith("postgres://")) {
            throw new IllegalArgumentException(
                    "DATABASE_URL 必须以 postgres://、postgresql:// 或 jdbc:postgresql: 开头");
        }
        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("DATABASE_URL 不是合法的 URL", ex);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("DATABASE_URL 缺少主机名");
        }
        int port = uri.getPort() < 0 ? DEFAULT_PORT : uri.getPort();
        String path = uri.getPath() == null ? "" : uri.getPath();
        String database = path.startsWith("/") ? path.substring(1) : path;
        if (database.isBlank()) {
            throw new IllegalArgumentException("DATABASE_URL 缺少数据库名");
        }
        String username = "";
        String password = "";
        String rawUserInfo = uri.getRawUserInfo();
        if (rawUserInfo != null && !rawUserInfo.isEmpty()) {
            int separator = rawUserInfo.indexOf(':');
            if (separator < 0) {
                username = decode(rawUserInfo);
            } else {
                username = decode(rawUserInfo.substring(0, separator));
                password = decode(rawUserInfo.substring(separator + 1));
            }
        }

        List<String> params = new ArrayList<>();
        String effectiveSslMode = null;
        String rawQuery = uri.getRawQuery();
        if (rawQuery != null && !rawQuery.isBlank()) {
            for (String pair : rawQuery.split("&")) {
                if (pair.isBlank()) {
                    continue;
                }
                int eq = pair.indexOf('=');
                String key = eq < 0 ? pair : pair.substring(0, eq);
                String value = eq < 0 ? "" : pair.substring(eq + 1);
                String lowerKey = key.toLowerCase(Locale.ROOT);
                if ("sslmode".equals(lowerKey)) {
                    if (!value.isBlank()) {
                        effectiveSslMode = value;
                    }
                    params.add("sslmode=" + value);
                } else if ("channel_binding".equals(lowerKey)) {
                    // pgJDBC names the property channelBinding; libpq/Neon uses channel_binding.
                    params.add("channelBinding=" + value);
                } else {
                    params.add(pair);
                }
            }
        }
        if (effectiveSslMode == null) {
            effectiveSslMode = fallbackSslMode;
            params.add("sslmode=" + effectiveSslMode);
        }
        String jdbcUrl = "jdbc:postgresql://" + host + ":" + port + "/" + database
                + "?" + String.join("&", params);
        return new Target(jdbcUrl, username, password, "DATABASE_URL", effectiveSslMode);
    }

    private static String appendSslMode(String jdbcUrl, String fallbackSslMode) {
        String effective = resolveSslMode(jdbcUrl, fallbackSslMode);
        if (hasSslMode(jdbcUrl)) {
            return jdbcUrl;
        }
        return jdbcUrl + (jdbcUrl.contains("?") ? "&" : "?") + "sslmode=" + effective;
    }

    private static String resolveSslMode(String jdbcUrl, String fallbackSslMode) {
        String query = jdbcUrl.contains("?") ? jdbcUrl.substring(jdbcUrl.indexOf('?') + 1) : "";
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equalsIgnoreCase("sslmode")) {
                String value = pair.substring(eq + 1);
                if (!value.isBlank()) {
                    return value;
                }
            }
        }
        return normalizeSslMode(fallbackSslMode);
    }

    private static boolean hasSslMode(String jdbcUrl) {
        String query = jdbcUrl.contains("?") ? jdbcUrl.substring(jdbcUrl.indexOf('?') + 1) : "";
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equalsIgnoreCase("sslmode")
                    && !pair.substring(eq + 1).isBlank()) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeSslMode(String value) {
        String mode = trimToNull(value);
        return mode == null ? DEFAULT_SSL_MODE : mode.toLowerCase(Locale.ROOT);
    }

    private static String decode(String value) {
        return UriUtils.decode(value, StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String first, String fallback) {
        String value = trimToNull(first);
        return value == null ? fallback : value;
    }

    private static String firstNonBlank(String first, String second, String fallback) {
        String value = trimToNull(first);
        if (value != null) {
            return value;
        }
        value = trimToNull(second);
        return value == null ? fallback : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
