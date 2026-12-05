package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Voucher;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Vouchers (UC1). Author: 523H0009. */
public interface VoucherRepository extends JpaRepository<Voucher, Long> {

    Optional<Voucher> findByCodeIgnoreCase(String code);

    /** SELECT ... FOR UPDATE, so two orders cannot take the last use (PC5). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Voucher v where upper(v.code) = upper(:code)")
    Optional<Voucher> findByCodeForUpdate(@Param("code") String code);

    java.util.List<Voucher> findAllByOrderByValidToDescCodeAsc();

    boolean existsByCodeIgnoreCase(String code);
}
