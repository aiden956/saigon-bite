package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Complaint;
import com.saigonbite.ofdh.domain.ComplaintStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Complaints (UC2 opens system reviews; S3 raises and decides them). Author: 523H0009. */
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {
    List<Complaint> findByOrderOrderId(Long orderId);

    @Query("select c from Complaint c join fetch c.order o join fetch o.customer join fetch o.hub join fetch o.payment "
            + "order by c.createdAt desc")
    List<Complaint> findAllWithDetails();

    @Query("select c from Complaint c join fetch c.order o join fetch o.customer join fetch o.hub join fetch o.payment "
            + "where c.status = :status order by c.createdAt desc")
    List<Complaint> findByStatusWithDetails(@Param("status") ComplaintStatus status);
}
