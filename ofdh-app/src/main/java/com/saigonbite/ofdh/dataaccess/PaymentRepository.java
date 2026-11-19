package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

/** Payments. Author: 523H0009. */
public interface PaymentRepository extends JpaRepository<Payment, Long> {
}
