package com.saigonbite.ofdh.config;

import com.saigonbite.ofdh.dataaccess.UserAccountRepository;
import com.saigonbite.ofdh.domain.KitchenStaff;
import com.saigonbite.ofdh.domain.UserAccount;
import com.saigonbite.ofdh.view.CurrentUser;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Loads an account by e-mail for the password check. Archived accounts load as disabled, so they cannot sign in
 * (A-10). Kitchen staff carry their hub. Author: 523H0009 (Le Duy Hai Dang).
 */
@Service
public class AccountDetailsService implements UserDetailsService {
    private final UserAccountRepository accounts;

    public AccountDetailsService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        UserAccount a = accounts.findByEmailIgnoreCase(email == null ? "" : email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
        Long hubId = a instanceof KitchenStaff k && k.getHub() != null ? k.getHub().getHubId() : null;
        CurrentUser user = new CurrentUser(a.getAccountId(), a.getFullName(), a.roleName(), hubId);
        return new AccountPrincipal(user, a.getEmail(), a.getPasswordHash(), a.isActive());
    }
}
