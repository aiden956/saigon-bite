package com.saigonbite.ofdh.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

/**
 * Ensures a fresh file-backed or in-memory H2 database is initialized once from db/02_create_tables.sql and
 * db/03_sample_data.sql before Hibernate validates the schema (ddl-auto: validate), while preserving all existing data
 * across restarts on persistent file databases. Author: 523H0009.
 */
@Component
public class DatabaseBootstrapper implements BeanPostProcessor {
    private static final Logger log = LoggerFactory.getLogger(DatabaseBootstrapper.class);
    private final boolean autoInit;
    private volatile boolean initialized;

    public DatabaseBootstrapper(@Value("${ofdh.db.auto-init:true}") boolean autoInit) {
        this.autoInit = autoInit;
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
        if (schemaExists(ds)) {
            log.info("Existing OFDH database schema detected; preserving persisted data.");
            return;
        }
        log.info("Initializing fresh OFDH database schema and seed catalog...");
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator();
        populator.setSqlScriptEncoding("UTF-8");
        populator.addScript(new ClassPathResource("db/02_create_tables.sql"));
        populator.addScript(new ClassPathResource("db/03_sample_data.sql"));
        populator.execute(ds);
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
