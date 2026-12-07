package com.saigonbite.ofdh.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Ensures a fresh file-backed or in-memory H2 database is initialized once from db/02_create_tables.sql and
 * db/03_sample_data.sql before Hibernate validates the schema (ddl-auto: validate), while preserving all existing data
 * across restarts on persistent file databases.
 *
 * <p>For file-backed H2, initialization runs on a standalone non-pooled connection that closes before HikariCP opens
 * its pool. Closing the last connection lets H2 flush and reopen the file database so CHECK (... IN (...)) constraints
 * bind to H2's permanent system session instead of a pooled connection that HikariCP later retires (H2 2.4.x).
 * Author: 523H0009.
 */
@Component
public class DatabaseBootstrapper implements BeanPostProcessor {
    private static final Logger log = LoggerFactory.getLogger(DatabaseBootstrapper.class);
    private final boolean autoInit;
    private final String jdbcUrl;
    private final String username;
    private final String password;
    private volatile boolean initialized;

    public DatabaseBootstrapper(@Value("${ofdh.db.auto-init:true}") boolean autoInit,
                                @Value("${spring.datasource.url:}") String jdbcUrl,
                                @Value("${spring.datasource.username:}") String username,
                                @Value("${spring.datasource.password:}") String password) {
        this.autoInit = autoInit;
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (autoInit && !initialized && bean instanceof DataSource ds) {
            synchronized (this) {
                if (!initialized) {
                    initializeIfEmpty(ds);
                    initialized = true;
                }
            }
        }
        return bean;
    }

    private void initializeIfEmpty(DataSource ds) {
        if (jdbcUrl != null && jdbcUrl.startsWith("jdbc:h2:file:")) {
            initializeStandaloneFileH2();
            return;
        }
        if (schemaExists(ds)) {
            log.info("Existing OFDH database schema detected; preserving persisted data.");
            return;
        }
        log.info("Initializing fresh OFDH database schema and seed catalog...");
        runScripts(ds);
    }

    private void initializeStandaloneFileH2() {
        try (Connection conn = DriverManager.getConnection(jdbcUrl, username, password)) {
            SingleConnectionDataSource single = new SingleConnectionDataSource(conn, true);
            if (schemaExists(single)) {
                log.info("Existing OFDH file database schema detected; preserving persisted data.");
                return;
            }
            log.info("Initializing fresh OFDH file database schema and seed catalog...");
            runScripts(single);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize file-backed H2 database", e);
        }
    }

    private void runScripts(DataSource target) {
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.setSqlScriptEncoding("UTF-8");
        populator.addScript(new ClassPathResource("db/02_create_tables.sql"));
        populator.addScript(new ClassPathResource("db/03_sample_data.sql"));
        populator.execute(target);
    }

    private boolean schemaExists(DataSource ds) {
        try (Connection c = ds.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'hub'");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (Exception e) {
            return false;
        }
    }
}
