package com.formsai.config;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
public class DatabaseConfig {

    private static final int DEFAULT_PORT = 5432;

    @Bean
    DataSource dataSource(AppProperties properties) {
        AppProperties.Database settings = properties.database();
        URI uri = URI.create(settings.url());
        if (uri.getScheme() == null || !uri.getScheme().startsWith("postgres") || uri.getHost() == null) {
            throw new IllegalStateException("DATABASE_URL must look like postgres://user:password@host:5432/database.");
        }
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(jdbcUrl(uri));
        dataSource.setMaximumPoolSize(settings.maxConnections());
        applyCredentials(dataSource, uri.getRawUserInfo());
        if (settings.ssl()) {
            dataSource.addDataSourceProperty("sslmode", "verify-full");
            dataSource.addDataSourceProperty("sslfactory", "org.postgresql.ssl.DefaultJavaSSLFactory");
        }
        return dataSource;
    }

    @Bean
    FlywayConfigurationCustomizer adoptExistingSchema(DataSource dataSource) {
        return configuration -> {
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            boolean hasLegacyLedger = Boolean.TRUE.equals(
                    jdbc.queryForObject("SELECT to_regclass('schema_migrations') IS NOT NULL", Boolean.class));
            if (hasLegacyLedger) {
                String applied = jdbc.queryForObject("SELECT COUNT(*)::text FROM schema_migrations", String.class);
                configuration.baselineOnMigrate(true).baselineVersion(applied);
            }
        };
    }

    @Bean
    TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    private String jdbcUrl(URI uri) {
        int port = uri.getPort() == -1 ? DEFAULT_PORT : uri.getPort();
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return "jdbc:postgresql://" + uri.getHost() + ":" + port + uri.getRawPath() + query;
    }

    private void applyCredentials(HikariDataSource dataSource, String userInfo) {
        if (userInfo == null) {
            return;
        }
        String[] parts = userInfo.split(":", 2);
        dataSource.setUsername(decode(parts[0]));
        dataSource.setPassword(parts.length == 2 ? decode(parts[1]) : null);
    }

    private String decode(String value) {
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
