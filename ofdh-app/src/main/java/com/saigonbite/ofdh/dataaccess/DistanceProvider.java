package com.saigonbite.ofdh.dataaccess;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Road distance from a hub to an address. A map service would replace the fixture table later (A-19). Author: 523H0009. */
public interface DistanceProvider {
    Optional<BigDecimal> distanceKm(Long hubId, Long addressId);

    /** Districts for which distances are known, offered when a customer registers an address (S2). */
    List<String> coveredDistricts();

    /** Makes the distances of a new address known. Returns false when the district is not covered. */
    boolean registerAddress(Long addressId, String district);
}
