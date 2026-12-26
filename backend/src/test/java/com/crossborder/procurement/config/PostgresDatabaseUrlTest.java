package com.crossborder.procurement.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostgresDatabaseUrlTest {

    @Test
    void parsesNeonPostgresUrlWithSslModeAndDecodesCredentials() {
        MockEnvironment env = new MockEnvironment().withProperty("DATABASE_URL",
                "postgres://neondb_owner:s%40cret%2Bpass@ep-test.ap-southeast-1.aws.neon.tech:5432/neondb?sslmode=require");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://ep-test.ap-southeast-1.aws.neon.tech:5432/neondb?sslmode=require");
        assertThat(target.username()).isEqualTo("neondb_owner");
        assertThat(target.password()).isEqualTo("s@cret+pass");
        assertThat(target.sslMode()).isEqualTo("require");
        assertThat(target.source()).isEqualTo("DATABASE_URL");
    }

    @Test
    void addsSslModeRequireWhenTheUrlDoesNotSpecifyOne() {
        MockEnvironment env = new MockEnvironment().withProperty("DATABASE_URL",
                "postgresql://user:pass@db.example.com:6543/mydb");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://db.example.com:6543/mydb?sslmode=require");
        assertThat(target.sslMode()).isEqualTo("require");
    }

    @Test
    void defaultsPortTo5432AndNormalizesChannelBindingForPgJdbc() {
        MockEnvironment env = new MockEnvironment().withProperty("DATABASE_URL",
                "postgres://user:pass@db.example.com/mydb?sslmode=require&channel_binding=require");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://db.example.com:5432/mydb?sslmode=require&channelBinding=require");
        assertThat(target.sslMode()).isEqualTo("require");
    }

    @Test
    void explicitSslModeInUrlWinsOverDbSslMode() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://postgres@localhost:55432/testdb?sslmode=disable")
                .withProperty("DB_SSLMODE", "require");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://localhost:55432/testdb?sslmode=disable");
        assertThat(target.sslMode()).isEqualTo("disable");
    }

    @Test
    void fallsBackToDiscreteDbFieldsWhenDatabaseUrlIsAbsent() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DB_HOST", "db.internal")
                .withProperty("DB_PORT", "5433")
                .withProperty("DB_NAME", "procurement")
                .withProperty("DB_USER", "app")
                .withProperty("DB_PASSWORD", "secret");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://db.internal:5433/procurement?sslmode=require");
        assertThat(target.username()).isEqualTo("app");
        assertThat(target.password()).isEqualTo("secret");
        assertThat(target.sslMode()).isEqualTo("require");
        assertThat(target.source()).isEqualTo("DB_* fields");
    }

    @Test
    void dbSslModeOverrideAppliesToFieldMode() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DB_HOST", "localhost")
                .withProperty("DB_NAME", "testdb")
                .withProperty("DB_USER", "postgres")
                .withProperty("DB_SSLMODE", "DISABLE");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://localhost:5432/testdb?sslmode=disable");
        assertThat(target.sslMode()).isEqualTo("disable");
        assertThat(target.password()).isEmpty();
    }

    @Test
    void databaseUrlTakesPriorityOverDiscreteFields() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://u:p@url-host:5432/url-db?sslmode=require")
                .withProperty("DB_HOST", "field-host")
                .withProperty("DB_NAME", "field-db");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).contains("url-host").contains("url-db");
        assertThat(target.jdbcUrl()).doesNotContain("field-host");
    }

    @Test
    void acceptsReadyMadeJdbcUrlAndAppendsSslMode() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("SPRING_DATASOURCE_URL", "jdbc:postgresql://localhost:5432/testdb")
                .withProperty("DB_USER", "postgres")
                .withProperty("DB_PASSWORD", "pw");
        PostgresDatabaseUrl.Target target = PostgresDatabaseUrl.resolve(env);

        assertThat(target.jdbcUrl()).isEqualTo(
                "jdbc:postgresql://localhost:5432/testdb?sslmode=require");
        assertThat(target.username()).isEqualTo("postgres");
        assertThat(target.password()).isEqualTo("pw");
    }

    @Test
    void rejectsUnsupportedSchemeAndBadPort() {
        assertThatThrownBy(() -> PostgresDatabaseUrl.fromUrl("mysql://u:p@host/db", "require"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DATABASE_URL");
        MockEnvironment env = new MockEnvironment()
                .withProperty("DB_HOST", "localhost")
                .withProperty("DB_PORT", "not-a-port");
        assertThatThrownBy(() -> PostgresDatabaseUrl.resolve(env))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("DB_PORT");
    }
}
