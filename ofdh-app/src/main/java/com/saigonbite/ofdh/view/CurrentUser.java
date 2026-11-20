package com.saigonbite.ofdh.view;

import java.io.Serializable;

/** The signed-in account kept in the HTTP session. Use case controllers take IDs only from here. Author: 523H0009. */
public record CurrentUser(Long accountId, String fullName, String role, Long hubId) implements Serializable {
    public static final String SESSION_KEY = "currentUser";

    public boolean isCustomer() { return "Customer".equals(role); }
}
