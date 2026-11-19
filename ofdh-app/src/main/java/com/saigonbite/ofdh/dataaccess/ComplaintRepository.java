package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Complaint;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Complaints (UC2 opens system reviews). Author: 523H0009. */
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByOrderOrderId(Long orderId);
}
