package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Shipper;
import org.springframework.data.jpa.repository.JpaRepository;

/** Shippers (UC2). Author: 523H0009. */
public interface ShipperRepository extends JpaRepository<Shipper, Long> {
}
