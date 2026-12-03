package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.UserAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accounts: sign-in by e-mail (T034) and the duplicate check of customer registration (S2). Author: 523H0009. */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<UserAccount> findAllByOrderByAccountId();
}
