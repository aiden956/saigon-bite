package com.saigonbite.ofdh.dataaccess;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Reads the distance fixture table hub_address_distance. A newly registered address gets the distances of the first
 * fixture address in the same district, so a new customer can order at once (S2, demo fixture A-19). Author: 523H0009.
 */
@Component
public class FixtureDistanceProvider implements DistanceProvider {
    private final JdbcTemplate jdbc;
    private final BigDecimal maxKm;

    public FixtureDistanceProvider(JdbcTemplate jdbc, @Value("${ofdh.pricing.max-distance-km:5}") BigDecimal maxKm) {
        this.jdbc = jdbc;
        this.maxKm = maxKm;
    }

    @Override
    public Optional<BigDecimal> distanceKm(Long hubId, Long addressId) {
        return jdbc.query("SELECT distance_km FROM hub_address_distance WHERE hub_id = ? AND address_id = ?",
                (rs, i) -> rs.getBigDecimal(1), hubId, addressId).stream().findFirst();
    }

    @Override
    public List<String> coveredDistricts() {
        // only districts that at least one active hub reaches within the delivery limit (A-02)
        return jdbc.queryForList("SELECT DISTINCT a.district FROM delivery_address a "
                + "JOIN hub_address_distance d ON d.address_id = a.address_id JOIN hub h ON h.hub_id = d.hub_id "
                + "WHERE h.status = 'Active' AND d.distance_km <= ? ORDER BY a.district", String.class, maxKm);
    }

    @Override
    public boolean registerAddress(Long addressId, String district) {
        List<Long> reference = jdbc.queryForList("SELECT MIN(a.address_id) FROM delivery_address a WHERE a.district = ? "
                + "AND a.address_id <> ? AND EXISTS (SELECT 1 FROM hub_address_distance d WHERE d.address_id = a.address_id)",
                Long.class, district, addressId);
        if (reference.isEmpty() || reference.get(0) == null) {
            return false;
        }
        jdbc.update("DELETE FROM hub_address_distance WHERE address_id = ?", addressId);
        jdbc.update("INSERT INTO hub_address_distance (hub_id, address_id, distance_km) "
                + "SELECT hub_id, ?, distance_km FROM hub_address_distance WHERE address_id = ?", addressId, reference.get(0));
        return true;
    }
}
