package com.saigonbite.ofdh.dataaccess;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Reads the distance fixture table hub_address_distance. Author: 523H0009. */
@Component
public class FixtureDistanceProvider implements DistanceProvider {
    private final JdbcTemplate jdbc;

    public FixtureDistanceProvider(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<BigDecimal> distanceKm(Long hubId, Long addressId) {
        return jdbc.query("SELECT distance_km FROM hub_address_distance WHERE hub_id = ? AND address_id = ?",
                (rs, i) -> rs.getBigDecimal(1), hubId, addressId).stream().findFirst();
    }
}
