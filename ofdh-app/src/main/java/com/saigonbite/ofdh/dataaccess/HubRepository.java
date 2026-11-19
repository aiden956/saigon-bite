package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Hub;
import com.saigonbite.ofdh.domain.HubStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Hubs (UC1, UC3, UC4). Author: 523H0009. */
public interface HubRepository extends JpaRepository<Hub, Long> {

    /** UC1: active hubs within the maximum distance of an address, nearest first (distance fixture, A-19). */
    @Query(value = """
            SELECT h.* FROM hub h
            JOIN hub_address_distance d ON d.hub_id = h.hub_id
            WHERE d.address_id = :addressId AND h.status = 'Active' AND d.distance_km <= :maxKm
            ORDER BY d.distance_km
            """, nativeQuery = true)
    List<Hub> findActiveWithin(@Param("addressId") Long addressId, @Param("maxKm") BigDecimal maxKm);

    /** UC1: SELECT ... FOR UPDATE on the hub row; every confirm for this hub is serialised (R1, R4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Hub h where h.hubId = :id")
    Optional<Hub> findByIdForUpdate(@Param("id") Long id);

    List<Hub> findByStatusOrderByName(HubStatus status);

    List<Hub> findAllByOrderByName();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndHubIdNot(String name, Long hubId);
}
