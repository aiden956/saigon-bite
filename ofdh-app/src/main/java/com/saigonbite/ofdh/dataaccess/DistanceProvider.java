package com.saigonbite.ofdh.dataaccess;

import java.math.BigDecimal;
import java.util.Optional;

/** Road distance from a hub to an address. A map service would replace the fixture table later (A-19). Author: 523H0009. */
public interface DistanceProvider {
    Optional<BigDecimal> distanceKm(Long hubId, Long addressId);
}
