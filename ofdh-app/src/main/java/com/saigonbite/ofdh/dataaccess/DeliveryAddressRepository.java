package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.DeliveryAddress;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Delivery addresses (UC1). Author: 523H0009. */
public interface DeliveryAddressRepository extends JpaRepository<DeliveryAddress, Long> {

    @Query("select a from DeliveryAddress a where a.customer.accountId = :customerId "
            + "and a.status = com.saigonbite.ofdh.domain.RecordStatus.Active order by a.addressId")
    List<DeliveryAddress> findActiveByCustomer(@Param("customerId") Long customerId);
}
