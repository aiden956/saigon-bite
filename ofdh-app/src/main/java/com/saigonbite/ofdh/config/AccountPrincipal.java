package com.saigonbite.ofdh.config;

import com.saigonbite.ofdh.view.CurrentUser;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * The signed-in account as Spring Security sees it. It carries the CurrentUser that every view and use case
 * controller reads, so IDs and the role always come from the authenticated principal (NFR2). The BCrypt hash is
 * dropped after sign-in and never printed (NFR3). Author: 523H0009 (Le Duy Hai Dang).
 */
public class AccountPrincipal implements UserDetails, CredentialsContainer {
    private final CurrentUser currentUser;
    private final String email;
    private String passwordHash;
    private final boolean active;

    public AccountPrincipal(CurrentUser currentUser, String email, String passwordHash, boolean active) {
        this.currentUser = currentUser;
        this.email = email;
        this.passwordHash = passwordHash;
        this.active = active;
    }

    /** Spring Security role of an OFDH role name, e.g. Kitchen becomes ROLE_KITCHEN. */
    public static String authority(String roleName) {
        return "ROLE_" + roleName.toUpperCase(java.util.Locale.ROOT);
    }

    public CurrentUser getCurrentUser() { return currentUser; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(authority(currentUser.role())));
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
    @Override public boolean isEnabled() { return active; }
    @Override public void eraseCredentials() { passwordHash = null; }

    @Override
    public String toString() {
        return "AccountPrincipal[" + currentUser.accountId() + ", " + currentUser.role() + "]";
    }
}
