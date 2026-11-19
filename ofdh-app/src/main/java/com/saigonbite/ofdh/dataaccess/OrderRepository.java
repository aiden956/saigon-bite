package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Order;
import com.saigonbite.ofdh.domain.OrderState;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Orders (UC1, S1, UC2, UC3). Author: 523H0009. */
public interface OrderRepository extends JpaRepository<Order, Long> {

    /** UC1: SELECT ... FROM orders WHERE idempotency_key = ? (UNIQUE index). */
    Optional<Order> findByIdempotencyKey(String key);

    /** A-03: the load of a hub is its Accepted plus Preparing orders. */
    @Query("select count(o) from Order o where o.hub.hubId = :hubId and o.state in "
            + "(com.saigonbite.ofdh.domain.OrderState.Accepted, com.saigonbite.ofdh.domain.OrderState.Preparing)")
    int countActiveByHub(@Param("hubId") Long hubId);

    /** A-15: open orders block archiving a hub. */
    @Query("select count(o) from Order o where o.hub.hubId = :hubId and o.state in "
            + "(com.saigonbite.ofdh.domain.OrderState.PendingKitchen, com.saigonbite.ofdh.domain.OrderState.Accepted, "
            + "com.saigonbite.ofdh.domain.OrderState.Preparing, com.saigonbite.ofdh.domain.OrderState.Ready, "
            + "com.saigonbite.ofdh.domain.OrderState.PickedUp)")
    int countOpenByHub(@Param("hubId") Long hubId);

    /** UC2: ready orders that no shipper has claimed yet. */
    @Query("select o from Order o join fetch o.hub where o.state = com.saigonbite.ofdh.domain.OrderState.Ready "
            + "and not exists (select d from Delivery d where d.order = o) order by o.readyAt")
    List<Order> findReadyUnclaimed();

    /** SELECT ... FOR UPDATE: serialises concurrent claims of one order (NFR5, T-07). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.orderId = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    /** S1 kitchen queue of one hub. */
    @Query("select o from Order o where o.hub.hubId = :hubId and o.state in :states order by o.placedAt")
    List<Order> findByHubAndStates(@Param("hubId") Long hubId, @Param("states") Collection<OrderState> states);

    @Query("select o from Order o join fetch o.hub where o.customer.accountId = :customerId order by o.placedAt desc")
    List<Order> findByCustomer(@Param("customerId") Long customerId);
}
