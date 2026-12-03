package com.saigonbite.ofdh.view;

import java.io.Serializable;

/**
 * The signed-in account, taken from the Spring Security principal (config.AccountPrincipal). Use case controllers
 * take account and hub IDs only from here, never from the request. Author: 523H0009.
 */
public record CurrentUser(Long accountId, String fullName, String role, Long hubId) implements Serializable {
    public boolean isCustomer() { return "Customer".equals(role); }

    /** Two letters for the avatar, e.g. "Nguyen Minh Anh" gives "NA". */
    public String initials() {
        String n = fullName == null ? "" : fullName.trim();
        if (n.isEmpty()) return "?";
        int last = n.lastIndexOf(' ');
        return (n.substring(0, 1) + (last >= 0 && last + 1 < n.length() ? n.substring(last + 1, last + 2) : "")).toUpperCase();
    }
}
