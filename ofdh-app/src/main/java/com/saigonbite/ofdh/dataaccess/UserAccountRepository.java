package com.saigonbite.ofdh.dataaccess;

import com.saigonbite.ofdh.domain.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accounts for the demo sign-in. Author: 523H0009. */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
}
