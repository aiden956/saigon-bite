package com.saigonbite.ofdh;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** The application starts from a clean database and the JPA mapping validates against the SQL tables (NFR7). Author: 523H0009. */
@SpringBootTest
class OfdhApplicationTests {
    @Autowired
    JdbcTemplate jdbc;

    @Test
    @DisplayName("Context loads; schema validated; sample data present")
    void contextLoads() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM hub", Integer.class)).isGreaterThanOrEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders", Integer.class)).isGreaterThan(300);
    }
}
