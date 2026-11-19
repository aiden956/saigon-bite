package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Delivery;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Deliveries (UC2). Author: 523H0009. */
public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d join fetch d.order where d.deliveryId = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") Long id);

    @Query("select count(d) > 0 from Delivery d where d.order.orderId = :orderId")
    boolean existsActiveForOrder(@Param("orderId") Long orderId);

    @Query("select d from Delivery d join fetch d.order o join fetch o.hub where d.shipper.accountId = :shipperId "
            + "order by d.claimedAt desc")
    List<Delivery> findByShipper(@Param("shipperId") Long shipperId);

    Optional<Delivery> findByOrderOrderId(Long orderId);
}
