package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Refund;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Refunds (S3; read by UC4). Author: 523H0009. */
public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByOrderOrderId(Long orderId);
}
