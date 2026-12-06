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

    /** S3: online orders awaiting refund processing by office staff. */
    @Query("select o from Order o join fetch o.customer join fetch o.hub join fetch o.payment p "
            + "where p.status = com.saigonbite.ofdh.domain.PaymentStatus.RefundPending order by o.closedAt desc")
    List<Order> findRefundPendingOrders();

    /** S4 (FR24): closed orders older than the retention cutoff not yet archived. */
    @Query("select o from Order o where o.archivedAt is null and o.closedAt is not null and o.closedAt < :cutoff "
            + "and o.state in (com.saigonbite.ofdh.domain.OrderState.Rejected, com.saigonbite.ofdh.domain.OrderState.Cancelled, "
            + "com.saigonbite.ofdh.domain.OrderState.Delivered, com.saigonbite.ofdh.domain.OrderState.Failed) order by o.closedAt")
    List<Order> findEligibleForArchive(@Param("cutoff") java.time.LocalDateTime cutoff);

    long countByArchivedAtIsNotNull();

    @Query("select o from Order o join fetch o.hub join fetch o.customer where o.archivedAt is not null order by o.archivedAt desc")
    List<Order> findArchivedOrders();
}
